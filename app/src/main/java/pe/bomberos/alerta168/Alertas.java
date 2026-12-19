package pe.bomberos.alerta168;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;

import java.util.List;

final class Alertas {
    static final String CANAL_ESTADO = "estado";
    static final String CANAL_ALERTA = "emergencia_compania";
    static final String URL_24H = "https://sgonorte.bomberosperu.gob.pe/24horas";

    static void crearCanales(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);

        NotificationChannel estado = new NotificationChannel(
                CANAL_ESTADO, "Vigilancia activa", NotificationManager.IMPORTANCE_LOW);
        estado.setShowBadge(false);
        nm.createNotificationChannel(estado);

        NotificationChannel alerta = new NotificationChannel(
                CANAL_ALERTA, "Emergencias de la compañía", NotificationManager.IMPORTANCE_HIGH);
        Uri sonido = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (sonido == null) sonido = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        AudioAttributes aa = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        alerta.setSound(sonido, aa);
        alerta.enableVibration(true);
        alerta.setVibrationPattern(new long[]{0, 900, 400, 900, 400, 900});
        alerta.enableLights(true);
        alerta.setLightColor(Color.RED);
        alerta.setBypassDnd(true);
        alerta.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(alerta);
    }

    static void mostrarEmergencia(Context c, Emergencia e, List<String> mias, String compania) {
        String unidades = String.join(", ", mias);
        String titulo = "🚒 Cía. " + compania + " — " + tipoCorto(e.tipo);
        String lugar = e.direccionCompleta();
        String resumen = unidades + (lugar.isEmpty() ? " · " + e.fecha : " · " + lugar);
        String detalle = e.tipo
                + (lugar.isEmpty() ? "" : "\n📍 " + lugar)
                + "\nUnidades: " + unidades + "\n" + e.fecha
                + "\nParte " + e.parte + " · " + e.estado
                + (e.lat != null ? "\nToca para abrir el mapa." : "\nToca para ver la página de bomberos.");
        int id = (int) (parseLong(e.parte) % 1_000_000_000L) + 10;
        Uri destino = e.lat != null
                ? Uri.parse("https://www.google.com/maps/search/?api=1&query=" + e.lat + "," + e.lng)
                : Uri.parse(URL_24H);
        publicar(c, id, titulo, resumen, detalle, destino);

    }

    static void prueba(Context c) {
        String compania = Prefs.compania(c);
        publicar(c, 2, "🚒 PRUEBA — Cía. " + compania,
                "Así llegará el aviso cuando salga una emergencia",
                "Esta es una alarma de prueba. Cuando una unidad de la compañía " + compania
                        + " sea despachada, verás aquí el tipo de emergencia, la dirección, la unidad y la hora.",
                Uri.parse(URL_24H));
    }

    private static void publicar(Context c, int id, String titulo, String resumen, String detalle, Uri destino) {
        crearCanales(c);
        Intent abrir = new Intent(Intent.ACTION_VIEW, destino);
        PendingIntent pi = PendingIntent.getActivity(c, id, abrir,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(c, CANAL_ALERTA)
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(Color.parseColor("#C62828"))
                .setContentTitle(titulo)
                .setContentText(resumen)
                .setStyle(new Notification.BigTextStyle().bigText(detalle))
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build();
        c.getSystemService(NotificationManager.class).notify(id, n);
    }

    /** "INCENDIO / ESTRUCTURAS / VIVIENDA / MATERIAL NOBLE" -> "INCENDIO · MATERIAL NOBLE" */
    static String tipoCorto(String tipo) {
        String[] p = tipo.split("\\s*/\\s*");
        if (p.length <= 1) return tipo;
        return p[0] + " · " + p[p.length - 1];
    }



    private static long parseLong(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return Math.abs((long) s.hashCode());
        }
    }
}
