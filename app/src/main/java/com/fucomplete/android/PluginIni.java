package com.fucomplete.android;

import java.util.Locale;

/** Lee el plugin.ini de PPSSPP. */
final class PluginIni {
    /** true si la sección [games] activa ULJM05500 (o ALL). */
    static boolean esParaJapones(String texto) {
        boolean juegos = false;
        for (String linea : texto.replace("\uFEFF", "").split("\n")) {
            String l = linea.trim();
            if (l.startsWith("[")) {
                juegos = l.toLowerCase(Locale.ROOT).startsWith("[games]");
                continue;
            }
            int i = l.indexOf('=');
            if (!juegos || i < 0) continue;
            String clave = l.substring(0, i).trim();
            boolean activo = l.substring(i + 1).trim().toLowerCase(Locale.ROOT).startsWith("true");
            if (activo && (clave.equalsIgnoreCase("ULJM05500") || clave.equalsIgnoreCase("ALL"))) return true;
        }
        return false;
    }
}
