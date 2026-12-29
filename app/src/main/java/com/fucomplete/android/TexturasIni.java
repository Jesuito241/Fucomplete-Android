package com.fucomplete.android;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Añade al textures.ini de PPSSPP las líneas de los iconos HD del mapa sin borrar las demás. */
final class TexturasIni {
    static final String CARPETA = "FUC_IconosMapa";
    private static final String[] CLAVES = {
            "00000000ce016a3830ba0418", "00000000d647f218988de085", "00000000ea98fcf415718085",
            "000000006b1d306c6ef914b7", "000000008bce426fd6440a2f", "0000000008032c5db408c2ad"};

    /** Quita solo las líneas de estos iconos y reactiva las que se habían desactivado al instalarlos. */
    static String quitar(String actual) {
        String salto = actual.contains("\r\n") ? "\r\n" : "\n";
        List<String> lineas = new ArrayList<>(Arrays.asList(actual.split("\r?\n", -1)));
        List<String> quitadas = new ArrayList<>();
        for (int i = lineas.size() - 1; i >= 0; i--) {
            String l = lineas.get(i).trim();
            int igual = l.indexOf('=');
            if (l.startsWith("#") || igual < 0 || !l.substring(igual + 1).trim().startsWith(CARPETA + "/")) continue;
            quitadas.add(l.substring(0, igual).trim().toLowerCase(Locale.ROOT));
            lineas.remove(i);
        }
        for (int i = 0; i < lineas.size(); i++) {
            String l = lineas.get(i);
            int igual = l.indexOf('=');
            if (l.startsWith("# ") && igual > 2
                    && quitadas.contains(l.substring(2, igual).trim().toLowerCase(Locale.ROOT))) {
                lineas.set(i, l.substring(2));
            }
        }
        return String.join(salto, lineas);
    }

    /**
     * Devuelve el textures.ini que hay que guardar, el mismo texto si ya estaba todo,
     * o null si el paquete instalado usa otro tipo de hash y estos iconos no funcionarían.
     */
    static String fusionar(String actual) {
        if (actual == null || actual.trim().isEmpty()) {
            actual = "[options]\nversion = 1\nhash = quick\n\n[hashes]\n";
        }
        String salto = actual.contains("\r\n") ? "\r\n" : "\n";
        List<String> lineas = new ArrayList<>(Arrays.asList(actual.split("\r?\n", -1)));
        Map<String, String> faltan = new LinkedHashMap<>();
        for (int i = 0; i < CLAVES.length; i++) {
            faltan.put(CLAVES[i], CARPETA + "/0" + (i + 1) + ".png");
        }
        String seccion = "";
        int inicio = -1;
        for (int i = 0; i < lineas.size(); i++) {
            String l = lineas.get(i).replace("\uFEFF", "").trim();
            if (l.startsWith("[")) {
                seccion = l.toLowerCase(Locale.ROOT);
                if (seccion.startsWith("[hashes]")) {
                    inicio = i;
                }
                continue;
            }
            int igual = l.indexOf('=');
            if (l.startsWith("#") || igual < 0) continue;
            String clave = l.substring(0, igual).trim().toLowerCase(Locale.ROOT);
            String valor = l.substring(igual + 1).trim();
            if (seccion.startsWith("[options]") && clave.equals("hash") && !valor.equalsIgnoreCase("quick")) {
                return null;
            }
            if (seccion.startsWith("[hashes]") && faltan.containsKey(clave)) {
                if (valor.equalsIgnoreCase(faltan.get(clave))) {
                    faltan.remove(clave);
                } else {
                    lineas.set(i, "# " + lineas.get(i)); // misma textura de otro paquete
                }
            }
        }
        if (faltan.isEmpty()) return actual;
        if (inicio < 0) {
            lineas.add("[hashes]");
            inicio = lineas.size() - 1;
        }
        int en = inicio + 1;
        for (Map.Entry<String, String> e : faltan.entrySet()) {
            lineas.add(en++, e.getKey() + " = " + e.getValue());
        }
        return String.join(salto, lineas);
    }
}
