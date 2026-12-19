package pe.bomberos.alerta168;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class MainActivity extends Activity {
    private static final int ROJO = Color.parseColor("#C62828");
    private static final int ROJO_OSCURO = Color.parseColor("#8E0000");
    private static final int GRIS = Color.parseColor("#F4F4F6");

    private TextView titulo, estado, recientes;
    private Button boton;
    private EditText compania;

    private final BroadcastReceiver receptor = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refrescar();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(ROJO_OSCURO);
        Alertas.crearCanales(this);
        construirPantalla();

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter f = new IntentFilter(MonitorService.ACCION_ACTUALIZADO);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receptor, f, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(receptor, f);
        }
        refrescar();
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            unregisterReceiver(receptor);
        } catch (Exception ignored) {
        }
    }

    private void construirPantalla() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(GRIS);
        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(raiz);

        // Encabezado rojo
        LinearLayout cab = new LinearLayout(this);
        cab.setOrientation(LinearLayout.VERTICAL);
        cab.setBackgroundColor(ROJO);
        cab.setPadding(dp(20), dp(28), dp(20), dp(24));
        titulo = texto("🚒 Alerta Cía. 168", 26, Color.WHITE, true);
        cab.addView(titulo);
        cab.addView(texto("Emergencias en tiempo real del CGBVP", 15, Color.parseColor("#FFCDD2"), false));
        raiz.addView(cab);

        LinearLayout cuerpo = new LinearLayout(this);
        cuerpo.setOrientation(LinearLayout.VERTICAL);
        cuerpo.setPadding(dp(16), dp(16), dp(16), dp(24));
        raiz.addView(cuerpo);

        // Tarjeta de estado
        LinearLayout tEstado = tarjeta();
        tEstado.addView(texto("Estado", 13, Color.GRAY, true));
        estado = texto("", 17, Color.BLACK, false);
        estado.setPadding(0, dp(4), 0, dp(12));
        tEstado.addView(estado);
        boton = new Button(this);
        boton.setTextSize(18);
        boton.setTextColor(Color.WHITE);
        boton.setTypeface(Typeface.DEFAULT_BOLD);
        boton.setOnClickListener(v -> alternar());
        tEstado.addView(boton, new LinearLayout.LayoutParams(-1, dp(60)));
        cuerpo.addView(tEstado);

        // Tarjeta de ajustes
        LinearLayout tAjustes = tarjeta();
        tAjustes.addView(texto("Número de compañía", 13, Color.GRAY, true));
        LinearLayout fila = new LinearLayout(this);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        compania = new EditText(this);
        compania.setInputType(InputType.TYPE_CLASS_NUMBER);
        compania.setTextSize(22);
        compania.setText(Prefs.compania(this));
        fila.addView(compania, new LinearLayout.LayoutParams(0, -2, 1));
        Button guardar = botonSecundario("Guardar");
        guardar.setOnClickListener(v -> guardarCompania());
        fila.addView(guardar);
        tAjustes.addView(fila);


        Button probar = botonSecundario("🔔 Probar alarma");
        probar.setOnClickListener(v -> Alertas.prueba(this));
        tAjustes.addView(probar, anchoCompleto());
        cuerpo.addView(tAjustes);

        // Tarjeta para que no se cierre en segundo plano (importante en Xiaomi/Redmi)
        LinearLayout tFondo = tarjeta();
        tFondo.addView(texto("Para que no se apague (Xiaomi / Redmi)", 13, Color.GRAY, true));
        tFondo.addView(texto("1) Quitar el ahorro de batería a esta app.\n"
                + "2) En la configuración de la app activar \"Inicio automático\" y en "
                + "\"Ahorro de batería\" elegir \"Sin restricciones\".", 14, Color.DKGRAY, false));
        Button bateria = botonSecundario("1) Quitar ahorro de batería");
        bateria.setOnClickListener(v -> pedirSinAhorro());
        tFondo.addView(bateria, anchoCompleto());
        Button ajustes = botonSecundario("2) Abrir configuración de la app");
        ajustes.setOnClickListener(v -> startActivity(new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))));
        tFondo.addView(ajustes, anchoCompleto());
        cuerpo.addView(tFondo);

        // Últimas emergencias
        LinearLayout tRecientes = tarjeta();
        tRecientes.addView(texto("Últimas emergencias de la compañía", 13, Color.GRAY, true));
        recientes = texto("", 15, Color.BLACK, false);
        recientes.setPadding(0, dp(6), 0, dp(6));
        tRecientes.addView(recientes);
        Button web = botonSecundario("Ver página de bomberos (direcciones)");
        web.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Alertas.URL_24H))));
        tRecientes.addView(web, anchoCompleto());
        cuerpo.addView(tRecientes);

        TextView pie = texto("Datos: \"Emergencias 24 Horas\" del Cuerpo General de Bomberos "
                + "Voluntarios del Perú. Se revisa cada 30 segundos.", 12, Color.GRAY, false);
        pie.setGravity(Gravity.CENTER);
        cuerpo.addView(pie);

        setContentView(scroll);
    }

    private void refrescar() {
        String c = Prefs.compania(this);
        titulo.setText("🚒 Alerta Cía. " + c);
        boolean activo = Prefs.activo(this);
        estado.setText(activo ? "✅ " + Prefs.estado(this) : "⛔ Detenido. No recibirás avisos.");
        boton.setText(activo ? "DETENER VIGILANCIA" : "ACTIVAR VIGILANCIA");
        boton.setBackground(fondo(activo ? Color.parseColor("#616161") : ROJO, 14));

        List<String> lista = Prefs.recientes(this);
        if (lista.isEmpty()) {
            recientes.setText("Todavía no hay emergencias registradas de la compañía " + c + ".");
        } else {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < lista.size() && i < 15; i++) {
                if (i > 0) sb.append("\n\n");
                sb.append("• ").append(lista.get(i));
            }
            recientes.setText(sb.toString());
        }
    }

    private void alternar() {
        boolean activo = !Prefs.activo(this);
        Prefs.get(this).edit().putBoolean("activo", activo).apply();
        Intent i = new Intent(this, MonitorService.class);
        if (activo) {
            Prefs.setEstado(this, "Iniciando…");
            startForegroundService(i);
            PowerManager pm = getSystemService(PowerManager.class);
            if (!pm.isIgnoringBatteryOptimizations(getPackageName())) pedirSinAhorro();
        } else {
            stopService(i);
            Prefs.setEstado(this, "Detenido");
        }
        refrescar();
    }

    private void guardarCompania() {
        String v = compania.getText().toString().trim();
        if (!v.matches("\\d{1,4}")) {
            Toast.makeText(this, "Escribe solo el número, por ejemplo 168", Toast.LENGTH_SHORT).show();
            return;
        }
        Prefs.get(this).edit().putString("compania", String.valueOf(Integer.parseInt(v)))
                .putString("recientes", "[]").apply();
        InputMethodManager imm = getSystemService(InputMethodManager.class);
        imm.hideSoftInputFromWindow(compania.getWindowToken(), 0);
        if (Prefs.activo(this)) {
            Intent i = new Intent(this, MonitorService.class);
            stopService(i);
            startForegroundService(i);
        }
        Toast.makeText(this, "Guardado: compañía " + v, Toast.LENGTH_SHORT).show();
        refrescar();
    }

    private void pedirSinAhorro() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }

    // ---------- ayudas de diseño ----------

    private TextView texto(String s, int sp, int color, boolean negrita) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (negrita) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private LinearLayout tarjeta() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(16), dp(14), dp(16), dp(14));
        l.setBackground(fondo(Color.WHITE, 16));
        l.setElevation(dp(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(14);
        l.setLayoutParams(lp);
        return l;
    }

    private Button botonSecundario(String s) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(ROJO);
        b.setBackground(fondo(Color.parseColor("#FFEBEE"), 12));
        return b;
    }

    private LinearLayout.LayoutParams anchoCompleto() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(50));
        lp.topMargin = dp(10);
        return lp;
    }

    private GradientDrawable fondo(int color, int radioDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radioDp));
        return g;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
