package pe.bomberos.alerta168;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

final class Prefs {
    private static final int MAX_RECIENTES = 30;

    static SharedPreferences get(Context c) {
        return c.getSharedPreferences("alerta", Context.MODE_PRIVATE);
    }

    static String compania(Context c) {
        return get(c).getString("compania", "168");
    }

    static boolean activo(Context c) {
        return get(c).getBoolean("activo", false);
    }

    static boolean voz(Context c) {
        return get(c).getBoolean("voz", true);
    }

    static String estado(Context c) {
        return get(c).getString("estado", "Detenido");
    }

    static void setEstado(Context c, String s) {
        get(c).edit().putString("estado", s).apply();
    }

    static synchronized void agregarReciente(Context c, String linea) {
        List<String> actual = recientes(c);
        actual.add(0, linea);
        JSONArray arr = new JSONArray();
        for (int i = 0; i < actual.size() && i < MAX_RECIENTES; i++) arr.put(actual.get(i));
        get(c).edit().putString("recientes", arr.toString()).apply();
    }

    static List<String> recientes(Context c) {
        List<String> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(get(c).getString("recientes", "[]"));
            for (int i = 0; i < arr.length(); i++) out.add(arr.getString(i));
        } catch (Exception ignored) {
        }
        return out;
    }
}
