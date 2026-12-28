package com.fucomplete.android;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Separa un .zip de mods en archivos del juego y plugins de PPSSPP. */
final class ZipMods {
    private static final long MAXIMO = 256L * 1024 * 1024; // total descomprimido

    interface Fuente { InputStream abrir() throws IOException; }

    static final class Archivo {
        final File temporal;
        final String plugin; // carpeta en PSP/PLUGINS, o null si es un archivo del juego
        final String ruta;   // nombre del archivo, o ruta dentro de la carpeta del plugin
        Archivo(File temporal, String plugin, String ruta) {
            this.temporal = temporal; this.plugin = plugin; this.ruta = ruta;
        }
    }

    static List<Archivo> abrir(Fuente fuente, String nombreZip, File temp) throws IOException {
        // primera pasada: qué carpetas del zip son plugins
        List<String> nombres = new ArrayList<>();
        try (ZipInputStream z = new ZipInputStream(fuente.abrir())) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                String n = limpia(e);
                if (n != null) nombres.add(n);
            }
        }
        String base = nombreZip.substring(0, nombreZip.length() - 4);
        Map<String, String> carpetas = new HashMap<>(); // ruta en el zip -> nombre del plugin
        Map<String, String> sueltos = new HashMap<>();  // .prx sin plugin.ini -> nombre del plugin
        for (String n : nombres) {
            if (nombreDe(n).equalsIgnoreCase("plugin.ini")) {
                String dir = dirDe(n);
                carpetas.put(dir, dir.isEmpty() ? base : nombreDe(dir.substring(0, dir.length() - 1)));
            }
        }
        for (String n : nombres) {
            if (n.toLowerCase(Locale.ROOT).endsWith(".prx") && carpetaDe(n, carpetas) == null) {
                String f = nombreDe(n);
                sueltos.put(n, f.substring(0, f.length() - 4));
            }
        }

        List<Archivo> salida = new ArrayList<>();
        long total = 0;
        byte[] buf = new byte[8192];
        try (ZipInputStream z = new ZipInputStream(fuente.abrir())) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                String n = limpia(e);
                if (n == null) continue;
                File t = File.createTempFile("zip", ".tmp", temp);
                try (OutputStream out = new FileOutputStream(t)) {
                    for (int r; (r = z.read(buf)) > 0; ) {
                        total += r;
                        if (total > MAXIMO) throw new IOException("zip demasiado grande");
                        out.write(buf, 0, r);
                    }
                }
                String dir = carpetaDe(n, carpetas);
                if (dir != null) {
                    salida.add(new Archivo(t, carpetas.get(dir), n.substring(dir.length())));
                } else if (sueltos.containsKey(n)) {
                    String carpeta = sueltos.get(n);
                    salida.add(new Archivo(t, carpeta, nombreDe(n)));
                    File ini = File.createTempFile("ini", ".tmp", temp);
                    try (OutputStream out = new FileOutputStream(ini)) {
                        out.write(("[options]\nversion = 1\ntype = prx\nfilename = " + nombreDe(n)
                                + "\n\n[games]\nULJM05500 = true\n").getBytes("UTF-8"));
                    }
                    salida.add(new Archivo(ini, carpeta, "plugin.ini"));
                } else {
                    salida.add(new Archivo(t, null, nombreDe(n)));
                }
            }
        }
        return salida;
    }

    /** Ruta de la entrada, o null si es una carpeta, basura de macOS o intenta salirse. */
    private static String limpia(ZipEntry e) {
        if (e.isDirectory()) return null;
        String n = e.getName().replace('\\', '/');
        if (n.startsWith("__MACOSX/")) return null;
        for (String p : n.split("/", -1)) {
            if (p.isEmpty() || p.equals(".") || p.equals("..")) return null;
        }
        return n;
    }

    /** La carpeta de plugin más profunda que contiene el archivo. */
    private static String carpetaDe(String n, Map<String, String> carpetas) {
        String mejor = null;
        for (String d : carpetas.keySet()) {
            if (n.startsWith(d) && (mejor == null || d.length() > mejor.length())) mejor = d;
        }
        return mejor;
    }

    private static String nombreDe(String n) { return n.substring(n.lastIndexOf('/') + 1); }

    private static String dirDe(String n) { return n.substring(0, n.lastIndexOf('/') + 1); }
}
