package pe.bomberos.alerta168;

import android.text.Html;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Una fila de la tabla "Emergencias 24 Horas" del CGBVP. */
final class Emergencia {
    String parte = "";
    String fecha = "";
    String tipo = "";
    String estado = "";
    String direccion = "";
    String distrito = "";
    Double lat, lng;
    final List<String> unidades = new ArrayList<>();

    private static final Pattern PARRAFO = Pattern.compile("<p[^>]*>([^<]*)</p>");
    private static final Pattern COORD = Pattern.compile("\\(\\s*(-?\\d+(?:\\.\\d+)?)\\s*,\\s*(-?\\d+(?:\\.\\d+)?)\\s*\\)");

    // Unidades como M168-1, AMB-168, AMB168-2, MED-168, CIST168-3, AMB-115-2, RESLIG-115
    private static final Pattern UNIDAD = Pattern.compile("^[A-Za-z]+-?(\\d+)(?:-\\d+)?$");
    private static final Pattern SPAN = Pattern.compile("<span>\\s*([^<]*?)\\s*</span>");

    /** Devuelve solo las unidades que pertenecen a la compañía indicada. */
    List<String> unidadesDe(String compania) {
        List<String> out = new ArrayList<>();
        int num;
        try {
            num = Integer.parseInt(compania.trim());
        } catch (NumberFormatException e) {
            return out;
        }
        for (String u : unidades) {
            Matcher m = UNIDAD.matcher(u.trim());
            if (m.matches()) {
                try {
                    if (Integer.parseInt(m.group(1)) == num) out.add(u.trim());
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return out;
    }

    boolean cerrado() {
        return estado.toUpperCase().contains("CERRADO");
    }

    /** Lee el HTML de la página y devuelve las emergencias listadas. */
    static List<Emergencia> parse(String html) {
        List<Emergencia> lista = new ArrayList<>();
        int inicio = html.indexOf("<tbody");
        if (inicio < 0) inicio = 0;
        String[] filas = html.substring(inicio).split("<tr");
        for (String fila : filas) {
            int fin = fila.indexOf("</tr>");
            if (fin >= 0) fila = fila.substring(0, fin);

            int ul = fila.indexOf("<ul");
            String datos = ul >= 0 ? fila.substring(0, ul) : fila;
            String maquinas = ul >= 0 ? fila.substring(ul) : "";

            List<String> campos = spans(datos);
            if (campos.size() < 3) continue;
            if (!campos.get(0).matches("\\d{6,}")) continue;

            Emergencia e = new Emergencia();
            e.parte = campos.get(0);
            e.fecha = campos.get(1);
            e.tipo = campos.get(2);
            e.estado = campos.size() > 3 ? campos.get(3) : "";
            Matcher pm = PARRAFO.matcher(datos);
            if (pm.find()) e.leerDireccion(decode(pm.group(1)));
            int finUl = maquinas.indexOf("</ul>");
            if (finUl >= 0) maquinas = maquinas.substring(0, finUl);
            for (String u : spans(maquinas)) {
                if (!u.isEmpty()) e.unidades.add(u);
            }
            lista.add(e);
        }
        return lista;
    }

    /** "AV. X MZ T LOTE (-12.17,-76.95) Nro. - SAN JUAN DE MIRAFLORES" */
    private void leerDireccion(String crudo) {
        String s = crudo;
        Matcher c = COORD.matcher(s);
        if (c.find()) {
            try {
                double la = Double.parseDouble(c.group(1));
                double lo = Double.parseDouble(c.group(2));
                if (la != 0 && lo != 0) {
                    lat = la;
                    lng = lo;
                }
            } catch (NumberFormatException ignored) {
            }
            s = s.substring(0, c.start()) + " " + s.substring(c.end());
        }
        int guion = s.lastIndexOf(" - ");
        if (guion >= 0) {
            distrito = s.substring(guion + 3).trim();
            s = s.substring(0, guion);
        }
        s = s.replaceAll("Nro\\.\\s*$", "").replaceAll("Nro\\.\\s+(?=\\S)", "Nro. ");
        direccion = s.replaceAll("\\s+", " ").trim();
    }

    String direccionCompleta() {
        if (direccion.isEmpty()) return distrito;
        if (distrito.isEmpty()) return direccion;
        return direccion + " – " + distrito;
    }

    private static List<String> spans(String s) {
        List<String> out = new ArrayList<>();
        Matcher m = SPAN.matcher(s);
        while (m.find()) out.add(decode(m.group(1)));
        return out;
    }

    private static String decode(String s) {
        return Html.fromHtml(s, Html.FROM_HTML_MODE_LEGACY).toString().trim();
    }
}
