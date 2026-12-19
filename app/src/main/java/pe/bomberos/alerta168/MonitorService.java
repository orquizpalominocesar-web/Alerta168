package pe.bomberos.alerta168;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.PowerManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Servicio en primer plano: cada 30 segundos lee la página "Emergencias 24 Horas"
 * del CGBVP y avisa cuando aparece una unidad de la compañía configurada.
 */
public class MonitorService extends Service {
    static final String ACCION_ACTUALIZADO = "pe.bomberos.alerta168.ACTUALIZADO";
    private static final int ID_ESTADO = 1;
    private static final long INTERVALO_MS = 120_000;
    private long esperaBloqueo = 0;

    private HandlerThread hilo;
    private Handler handler;
    private PowerManager.WakeLock wakeLock;
    private volatile boolean corriendo;

    @Override
    public void onCreate() {
        super.onCreate();
        if (java.net.CookieHandler.getDefault() == null) {
            java.net.CookieHandler.setDefault(
                    new java.net.CookieManager(null, java.net.CookiePolicy.ACCEPT_ALL));
        }
        Alertas.crearCanales(this);
        Notification n = notificacionEstado("Iniciando…");
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(ID_ESTADO, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(ID_ESTADO, n);
        }

        PowerManager pm = getSystemService(PowerManager.class);
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "alerta168:vigilancia");
        wakeLock.setReferenceCounted(false);
        wakeLock.acquire();

        hilo = new HandlerThread("vigilancia");
        hilo.start();
        handler = new Handler(hilo.getLooper());
        corriendo = true;
        handler.post(revisar);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        corriendo = false;
        if (handler != null) handler.removeCallbacksAndMessages(null);
        if (hilo != null) hilo.quitSafely();
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        Prefs.setEstado(this, "Detenido");
        avisarPantalla();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private final Runnable revisar = new Runnable() {
        @Override
        public void run() {
            if (!corriendo) return;
            long espera = INTERVALO_MS;
            try {
                revisarPagina();
                esperaBloqueo = 0;
            } catch (Exception e) {
                String m = String.valueOf(e.getMessage());
                if (m.contains("Prohibido") || m.contains("HTTP 403") || m.contains("HTTP 429")) {
                    esperaBloqueo = esperaBloqueo == 0 ? 5 * 60_000L : Math.min(esperaBloqueo * 2, 15 * 60_000L);
                    espera = esperaBloqueo;
                    actualizarEstado("La página de bomberos pausó el acceso. Vuelvo a revisar en "
                            + (espera / 60_000) + " min (" + hora() + ")");
                } else {
                    actualizarEstado("Sin conexión con bomberos (" + motivo(e) + "), reintentando… (" + hora() + ")");
                }
            }
            if (corriendo) handler.postDelayed(this, espera + (long) (Math.random() * 10_000));
        }
    };

    private void revisarPagina() throws IOException {
        String html = descargar(Alertas.URL_24H);
        List<Emergencia> filas = Emergencia.parse(html);
        if (filas.isEmpty() && !html.contains("Prohibido")) {
            try {
                Thread.sleep(3000);
            } catch (InterruptedException ignored) {
            }
            html = descargar(Alertas.URL_24H);
            filas = Emergencia.parse(html);
        }
        if (filas.isEmpty()) throw new IOException("página sin datos (" + html.length() + "): " + resumen(html));

        String compania = Prefs.compania(this);
        SharedPreferences p = Prefs.get(this);
        Set<String> vistos = new HashSet<>(p.getStringSet("vistos_" + compania, new HashSet<>()));
        Set<String> partesActuales = new HashSet<>();

        for (Emergencia e : filas) {
            partesActuales.add(e.parte);
            List<String> mias = e.unidadesDe(compania);
            if (mias.isEmpty()) continue;

            boolean nueva = false;
            for (String u : mias) {
                if (vistos.add(e.parte + "|" + u)) nueva = true;
            }
            if (!nueva) continue;

            String lugar = e.direccionCompleta();
            Prefs.agregarReciente(this, e.fecha + "\n" + e.tipo + "\n"
                    + (lugar.isEmpty() ? "" : "📍 " + lugar + "\n")
                    + String.join(", ", mias) + " · Parte " + e.parte);
            // Solo suena si la emergencia sigue en curso (evita alarmas de algo ya cerrado).
            if (!e.cerrado()) Alertas.mostrarEmergencia(this, e, mias, compania);
        }

        // Olvidamos partes que ya salieron de la lista de 24 horas.
        vistos.removeIf(k -> !partesActuales.contains(k.substring(0, Math.max(0, k.indexOf('|')))));
        p.edit().putStringSet("vistos_" + compania, vistos).apply();

        actualizarEstado("Última revisión " + hora() + " · " + filas.size() + " emergencias en 24 h");
    }

    private String descargar(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20_000);
        c.setReadTimeout(45_000);
        c.setUseCaches(false);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36");
        c.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
        c.setRequestProperty("Accept-Language", "es-PE,es;q=0.9");
        c.setRequestProperty("Referer", "https://sgonorte.bomberosperu.gob.pe/24horas");
        c.setRequestProperty("Cache-Control", "no-cache");
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                char[] buf = new char[8192];
                int n;
                while ((n = r.read(buf)) > 0) sb.append(buf, 0, n);
            }
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }

    private static String motivo(Exception e) {
        if (e instanceof javax.net.ssl.SSLException) return "certificado SSL";
        if (e instanceof java.net.UnknownHostException) return "sin internet";
        if (e instanceof java.net.SocketTimeoutException) return "tardó demasiado";
        String m = e.getMessage();
        if (m == null) m = e.getClass().getSimpleName();
        return m.length() > 200 ? m.substring(0, 200) : m;
    }

    private static String resumen(String html) {
        String t = "";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?is)<title>(.*?)</title>").matcher(html);
        if (m.find()) t = m.group(1).trim() + " | ";
        String txt = html.replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", " ")
                .replaceAll("<[^>]+>", " ").replace("&nbsp;", " ").replaceAll("\\s+", " ").trim();
        String r = t + txt;
        return r.length() > 150 ? r.substring(0, 150) : r;
    }

    private void actualizarEstado(String texto) {
        Prefs.setEstado(this, texto);
        getSystemService(NotificationManager.class).notify(ID_ESTADO, notificacionEstado(texto));
        avisarPantalla();
    }

    private void avisarPantalla() {
        sendBroadcast(new Intent(ACCION_ACTUALIZADO).setPackage(getPackageName()));
    }

    private Notification notificacionEstado(String texto) {
        PendingIntent pi = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this, Alertas.CANAL_ESTADO)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("Vigilando Cía. " + Prefs.compania(this))
                .setContentText(texto)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pi)
                .build();
    }

    private static String hora() {
        return new SimpleDateFormat("hh:mm a", new Locale("es", "PE")).format(new Date());
    }
}
