package com.fucomplete.android;

import android.content.Context;
import android.net.Uri;
import android.os.StatFs;

import org.tukaani.xz.XZInputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Parcheo de la ISO de Monster Hunter Portable 2nd G con FUComplete.
 * Sigue los mismos pasos que FUCTool: comprobar hash, (parche compat si es UMD),
 * descifrar DATA.BIN dentro de la ISO, aplicar FUC.xdelta y comprobar el resultado.
 */
final class IsoPatcher {

    interface Escucha {
        void paso(int n, int total, String texto);

        void progreso(long hecho, long total);
    }

    /** Lleva la cuenta de los pasos ("paso 2 de 5") y avisa a la escucha. */
    private static final class Pasos {
        final Escucha e;
        int n = 0;
        int total;

        Pasos(Escucha e, int total) {
            this.e = e;
            this.total = total;
        }

        void siguiente(String texto) {
            n++;
            e.paso(n, total, texto);
        }
    }

    static final String MD5_UMD = "1f76ee9ccbd6d39158f06e6e5354a5bd";
    static final String MD5_PSN = "cc39d070b2d2c44c9ac8187e00b75dc4";

    /** ISO de FUComplete 1.4.0 en ingles (la que crea FUCTool), sin ningun otro cambio. */
    static final String MD5_FUC = "e24eef00987be415166ca49dec7446c7";

    // Tamanos de salida de los parches de FUComplete 1.4.0 (para la barra de progreso)
    private static final long TAM_SALIDA_COMPAT = 895582208L;
    private static final long TAM_SALIDA_FUC = 796008448L;
    // Espacio libre recomendado en la memoria interna (en el peor momento coexisten ~1,8 GB)
    static final long ESPACIO_NECESARIO = 2300L * 1024 * 1024;

    private IsoPatcher() {
    }

    // ------------------------------------------------------------------
    // Punto de entrada
    // ------------------------------------------------------------------
    static String parchear(Context ctx, Uri iso, Uri parche, String nombreParche,
                           List<Uri> extras, List<String> nombresExtras, Uri salida,
                           File trabajo, final Escucha e) throws Exception {
        final Pasos pasos = new Pasos(e, 5 + extras.size() + (extras.isEmpty() ? 0 : 1) + 1);
        limpiar(trabajo);
        if (!trabajo.exists() && !trabajo.mkdirs()) {
            throw new IOException(Idioma.t("No pude crear la carpeta de trabajo.", "Could not create the work folder."));
        }
        try {
            long libre = new StatFs(trabajo.getPath()).getAvailableBytes();
            if (libre < ESPACIO_NECESARIO) {
                throw new IOException(Idioma.t("Falta espacio: hay ", "Not enough space: ") + (libre / 1048576) + Idioma.t(" MB libres y se necesitan unos ", " MB free, about ")
                        + (ESPACIO_NECESARIO / 1048576) + Idioma.t(" MB. Libera espacio y vuelve a intentarlo.", " MB needed. Free some space and try again."));
            }

            // 1. Parches: FUComplete ya descargado y guardado en la app
            pasos.siguiente(Idioma.t("Preparando el parcheo", "Preparing"));
            File fuc = new File(trabajo, "FUC.xdelta");
            File compat = new File(trabajo, "compat.xdelta");
            File config = new File(trabajo, "config.json");
            // 2. Copiar la ISO comprobando su hash
            pasos.siguiente(Idioma.t("Copiando la ISO y comprobando su hash", "Copying the ISO and checking its hash"));
            File actual = new File(trabajo, "base.iso");
            String md5 = copiarUri(ctx, iso, actual, e, MessageDigest.getInstance("MD5"));
            final boolean yaFuc = MD5_FUC.equals(md5);
            if (!yaFuc && actual.length() == TAM_SALIDA_FUC) {
                throw new IOException(Idioma.t("Esta ISO de FUComplete ya fue modificada (MD5 ", "This FUComplete ISO was already modified (MD5 ") + md5
                        + Idioma.t("). Usa la ISO japonesa original o la de FUComplete en inglés recién creada con FUCTool.", "). Use the original Japanese ISO or a clean English FUComplete ISO made with FUCTool."));
            }
            boolean umd = MD5_UMD.equals(md5);
            final boolean conocida = umd || MD5_PSN.equals(md5);
            if (!yaFuc) {
                if (!Descarga.lista(ctx)) {
                    throw new IOException(Idioma.t("Falta FUComplete. Abre la app con internet para descargarlo.", "FUComplete is missing. Open the app with internet to download it."));
                }
                for (File d : new File[]{fuc, compat, config}) {
                    copiarUri(ctx, Uri.fromFile(new File(Descarga.carpeta(ctx), d.getName())), d, e, null);
                }
            } else {
                // ya trae FUComplete: se saltan compat, descifrado y FUC.xdelta
                pasos.total = 4 + extras.size();
            }

            if (!yaFuc && !conocida) {
                // Volcado no reconocido: se decide por su contenido. En la version PSN la zona
                // entre 1,9 MB y 104 MB esta a cero; en la de UMD tiene datos y el parche de
                // compatibilidad la pone a cero.
                umd = !zonaDeCeros(actual);
            }

            if (!yaFuc) {
                final File fucIso = new File(trabajo, "fuc.iso");
                // 3. Parche de compatibilidad (solo ISO de UMD)
                if (umd) {
                    pasos.total += 1;
                    if (!compat.exists()) {
                        throw new IOException(Idioma.t("Tu ISO es de UMD y hace falta compat.xdelta. ", "Your ISO is from UMD and needs compat.xdelta. ")
                                + Idioma.t("Elige el zip completo de FUComplete, no solo FUC.xdelta.", "Pick the full FUComplete zip, not just FUC.xdelta."));
                    }
                    pasos.siguiente(conocida ? Idioma.t("Parche de compatibilidad (UMD)", "Compatibility patch (UMD)") : Idioma.t("Parche de compatibilidad (ISO no reconocida)", "Compatibility patch (unknown ISO)"));
                    byte[] bruto = leerArchivo(compat);
                    byte[] limpio = Vcdiff.quitarSecundaria(bruto, new Vcdiff.Descompresor() {
                        @Override
                        public byte[] descomprimir(byte[] datos, int off, int len, int tam) throws IOException {
                            byte[] out = new byte[tam];
                            try (DataInputStream in = new DataInputStream(
                                    new XZInputStream(new ByteArrayInputStream(datos, off, len)))) {
                                in.readFully(out);
                            }
                            return out;
                        }
                    });
                    File compatLimpio = new File(trabajo, "compat_fix.xdelta");
                    escribirArchivo(compatLimpio, limpio);
                    File compatIso = new File(trabajo, "compat.iso");
                    ejecutarXdelta(actual, compatLimpio, compatIso, TAM_SALIDA_COMPAT, trabajo, e,
                            conocida ? "" : Idioma.t("Tu ISO tiene un MD5 distinto de los oficiales (", "Your ISO MD5 differs from the official ones (") + md5 + Idioma.t(") y no se pudo adaptar: ", ") and could not be adapted: ")
                                    + Idioma.t("probablemente es otro volcado, incompatible con FUComplete.", "it is probably another dump, incompatible with FUComplete."));
                    borrar(actual);
                    borrar(compat);
                    borrar(compatLimpio);
                    actual = compatIso;
                }

                // 4. Descifrar DATA.BIN dentro de la ISO
                pasos.siguiente(Idioma.t("Descifrando DATA.BIN", "Decrypting DATA.BIN"));
                try (RandomAccessFile f = new RandomAccessFile(actual, "rw")) {
                    long[] loc = IsoReader.buscar(f, "PSP_GAME/USRDIR/DATA.BIN");
                    if (loc == null) {
                        throw new IOException(Idioma.t("No encuentro PSP_GAME/USRDIR/DATA.BIN dentro de la ISO.", "PSP_GAME/USRDIR/DATA.BIN not found in the ISO."));
                    }
                    DataCipher.descifrarDataBin(f, loc[0], loc[1], new DataCipher.Progreso() {
                        @Override
                        public void avance(long hecho, long total) {
                            e.progreso(hecho, total);
                        }
                    });
                }

                // 5. Parche principal de FUComplete
                pasos.siguiente(Idioma.t("Aplicando el parche de FUComplete", "Applying the FUComplete patch"));
                ejecutarXdelta(actual, fuc, fucIso, TAM_SALIDA_FUC, trabajo, e,
                        conocida ? "" : Idioma.t("Tu ISO tiene un MD5 distinto de los oficiales (", "Your ISO MD5 differs from the official ones (") + md5 + Idioma.t(") y no coincide con lo que espera FUComplete: ", ") and does not match what FUComplete expects: ")
                                + Idioma.t("probablemente es otro volcado, incompatible.", "it is probably another, incompatible dump."));
                borrar(actual);
                borrar(fuc);
                actual = fucIso;
            }
            File fucIso = actual;

            // 5b. Parches extra (.xdelta), por ejemplo el parche en español
            File resultado = fucIso;
            String md5Fuc = null;
            // la comprobacion tiene su propio paso para que la barra no vuelva a empezar
            if (yaFuc) {
                md5Fuc = md5; // ya comprobado al copiar
            } else if (!extras.isEmpty()) {
                pasos.siguiente(Idioma.t("Comprobando la ISO de FUComplete", "Checking the FUComplete ISO"));
                md5Fuc = md5De(resultado, e);
                List<String> validosFuc = leerChecksums(config);
                if (!validosFuc.isEmpty() && !validosFuc.contains(md5Fuc)) {
                    throw new IOException(Idioma.t("La ISO parcheada no coincide con FUComplete 1.4.0 (MD5 ", "The patched ISO does not match FUComplete 1.4.0 (MD5 ") + md5Fuc
                            + Idioma.t("), así que no se aplica el parche en español.", "), so the Spanish patch is not applied."));
                }
            }
            for (int k = 0; k < extras.size(); k++) {
                String nom = k < nombresExtras.size() && nombresExtras.get(k) != null ? nombresExtras.get(k) : "extra";
                pasos.siguiente(Idioma.t("Aplicando el parche en ", "Applying patch: ") + nom.toLowerCase());
                File px = new File(trabajo, "extra" + k + ".xdelta");
                copiarUri(ctx, extras.get(k), px, e, null);
                byte[] bruto = leerArchivo(px);
                if (k == 0) {
                    String esperado = valorDe(Vcdiff.appHeader(bruto), "src_md5=");
                    if (esperado != null && !esperado.equalsIgnoreCase(md5Fuc)) {
                        throw new IOException(Idioma.t("El parche extra \"", "The extra patch \"") + nom + Idioma.t("\" es para otra ISO ", "\" is for another ISO ")
                                + Idioma.t("(espera MD5 ", "(expects MD5 ") + esperado + Idioma.t(" y la tuya es ", " and yours is ") + md5Fuc + ").");
                    }
                }
                File usar = px;
                int idSec = Vcdiff.idSecundaria(bruto);
                if (idSec == 2) {
                    byte[] limpio = Vcdiff.quitarSecundaria(bruto, new Vcdiff.Descompresor() {
                        @Override
                        public byte[] descomprimir(byte[] datos, int off, int len, int tam) throws IOException {
                            byte[] out = new byte[tam];
                            try (DataInputStream in = new DataInputStream(
                                    new XZInputStream(new ByteArrayInputStream(datos, off, len)))) {
                                in.readFully(out);
                            }
                            return out;
                        }
                    });
                    usar = new File(trabajo, "extra" + k + "_fix.xdelta");
                    escribirArchivo(usar, limpio);
                } else if (idSec != 0 && idSec != 1) {
                    throw new IOException(Idioma.t("El parche extra \"", "The extra patch \"") + nom + Idioma.t("\" usa una compresión no soportada (", "\" uses unsupported compression (") + idSec + ").");
                }
                File sal = new File(trabajo, "extra" + k + ".iso");
                ejecutarXdelta(resultado, usar, sal, resultado.length(), trabajo, e, "");
                borrar(resultado);
                borrar(px);
                borrar(usar);
                resultado = sal;
            }
            fucIso = resultado;

            pasos.siguiente(Idioma.t("Preparando números de daño", "Preparing upgrades"));
            android.content.SharedPreferences mej = ctx.getSharedPreferences("mejoras", Context.MODE_PRIVATE);
            if (mej.getBoolean("box999", false)) {
                File px = new File(trabajo, "box999.xdelta");
                try (InputStream in = ctx.getAssets().open("mods/BOX999.xdelta");
                     OutputStream o = new FileOutputStream(px)) {
                    byte[] buf = new byte[4096];
                    for (int n; (n = in.read(buf)) > 0; ) o.write(buf, 0, n);
                }
                File sal = new File(trabajo, "box999.iso");
                ejecutarXdelta(fucIso, px, sal, fucIso.length(), trabajo, e, "");
                borrar(fucIso);
                borrar(px);
                fucIso = sal;
            }
            if (mej.getBoolean("nodos", false)) ModsJp.nodos(ctx, fucIso);
            DanoJp.aplicar(ctx, fucIso);
            CamaraJp.aplicar(ctx, fucIso);

            // 6. Guardar la ISO donde el usuario eligio, comprobando su hash
            pasos.siguiente(Idioma.t("Guardando la ISO parcheada", "Saving the patched ISO"));
            String md5Final = copiarAUri(ctx, fucIso, salida, e);
            borrar(fucIso);

            List<String> validos = leerChecksums(config);
            StringBuilder sb = new StringBuilder(Idioma.t("Listo: la ISO de FUComplete se guardó donde elegiste.", "Done: the FUComplete ISO was saved where you chose."));
            if (!extras.isEmpty()) {
                sb.setLength(0);
                sb.append(Idioma.t("Listo: la ISO de FUComplete en español se guardó donde elegiste.", "Done: the Spanish FUComplete ISO was saved where you chose."));
            }
            // el MD5 ya no coincide con el oficial porque se añade el mod apagado
            sb.append("\nMD5: ").append(md5Final);
            return sb.toString();
        } finally {
            limpiar(trabajo);
        }
    }

    // ------------------------------------------------------------------
    // xdelta3
    // ------------------------------------------------------------------
    private static void ejecutarXdelta(File fuente, File parche, final File salida, final long estimado,
                                       File trabajo, final Escucha e, String pista) throws IOException {
        File log = new File(trabajo, "xdelta3.log");
        final boolean[] fin = {false};
        Thread vigia = new Thread(new Runnable() {
            @Override
            public void run() {
                while (!fin[0]) {
                    e.progreso(Math.min(salida.length(), estimado), estimado);
                    try {
                        Thread.sleep(500);
                    } catch (InterruptedException x) {
                        return;
                    }
                }
            }
        });
        vigia.start();
        int r;
        try {
            r = Xdelta3.run(new String[]{"xdelta3", "-d", "-f", "-B", "33554432",
                    "-s", fuente.getAbsolutePath(), parche.getAbsolutePath(), salida.getAbsolutePath()},
                    log.getAbsolutePath());
        } catch (UnsatisfiedLinkError ex) {
            throw new IOException(Idioma.t("Esta compilación de la app no incluye el motor xdelta3 ", "This build does not include the xdelta3 engine ")
                    + Idioma.t("(falló la parte nativa del build).", "(the native part of the build failed)."));
        } finally {
            fin[0] = true;
            vigia.interrupt();
        }
        if (r != 0) {
            throw new IOException((pista == null || pista.isEmpty() ? "" : pista + "\n")
                    + Idioma.t("xdelta3 terminó con error ", "xdelta3 failed with error ") + r + ": " + ultimasLineas(log));
        }
        e.progreso(estimado, estimado);
    }

    private static String ultimasLineas(File log) {
        try {
            byte[] b = leerArchivo(log);
            String s = new String(b, StandardCharsets.UTF_8).trim();
            return s.length() > 400 ? s.substring(s.length() - 400) : s;
        } catch (IOException ex) {
            return Idioma.t("(sin detalles)", "(no details)");
        }
    }

    // ------------------------------------------------------------------
    // Zip y archivos
    // ------------------------------------------------------------------
    private static final class Contador extends FilterInputStream {
        long total;

        Contador(InputStream in) {
            super(in);
        }

        @Override
        public int read() throws IOException {
            int b = super.read();
            if (b >= 0) {
                total++;
            }
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int n = super.read(b, off, len);
            if (n > 0) {
                total += n;
            }
            return n;
        }

        @Override
        public long skip(long n) throws IOException {
            long s = super.skip(n);
            if (s > 0) {
                total += s;
            }
            return s;
        }
    }

    private static void extraerDelZip(Context ctx, Uri zip, File dir, Escucha e) throws IOException {
        long tamZip = tamano(ctx, zip);
        try (InputStream raw = ctx.getContentResolver().openInputStream(zip)) {
            if (raw == null) {
                throw new IOException(Idioma.t("No pude abrir el zip de FUComplete.", "Could not open the FUComplete zip."));
            }
            Contador cont = new Contador(raw);
            ZipInputStream zis = new ZipInputStream(new java.io.BufferedInputStream(cont, 1 << 20));
            byte[] buf = new byte[1 << 20];
            long ultimoAviso = 0;
            int encontrados = 0;
            ZipEntry en;
            while ((en = zis.getNextEntry()) != null && encontrados < 3) {
                String n = en.getName().replace('\\', '/');
                File destino = null;
                if (n.endsWith("res/patches/FUC.xdelta")) {
                    destino = new File(dir, "FUC.xdelta");
                } else if (n.endsWith("res/patches/compat.xdelta")) {
                    destino = new File(dir, "compat.xdelta");
                } else if (n.endsWith("res/config.json")) {
                    destino = new File(dir, "config.json");
                }
                if (destino == null) {
                    continue;
                }
                encontrados++;
                try (OutputStream out = new FileOutputStream(destino)) {
                    int m;
                    while ((m = zis.read(buf)) > 0) {
                        out.write(buf, 0, m);
                        if (tamZip > 0 && cont.total - ultimoAviso >= (4L << 20)) {
                            e.progreso(cont.total, tamZip);
                            ultimoAviso = cont.total;
                        }
                    }
                }
            }
        } catch (IOException ex) {
            throw new IOException(Idioma.t("No pude leer el zip (", "Could not read the zip (") + ex.getMessage() + "). "
                    + Idioma.t("Prueba a elegir el archivo FUC.xdelta suelto.", "Try picking FUC.xdelta on its own."));
        }
    }

    /** Copia un Uri a un archivo local. Devuelve el hash (hex) si se pasa un MessageDigest, si no null. */
    private static String copiarUri(Context ctx, Uri origen, File destino, Escucha e, MessageDigest md)
            throws IOException {
        long total = tamano(ctx, origen);
        try (InputStream in = ctx.getContentResolver().openInputStream(origen);
             OutputStream out = new FileOutputStream(destino)) {
            if (in == null) {
                throw new IOException(Idioma.t("No pude abrir el archivo elegido.", "Could not open the chosen file."));
            }
            byte[] buf = new byte[1 << 20];
            long hecho = 0;
            long ultimo = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (md != null) {
                    md.update(buf, 0, n);
                }
                hecho += n;
                if (total > 0 && hecho - ultimo >= (4L << 20)) {
                    e.progreso(hecho, total);
                    ultimo = hecho;
                }
            }
            if (total > 0) {
                e.progreso(hecho, total);
            }
        }
        return md == null ? null : hex(md.digest());
    }

    /** Copia un archivo local a un Uri y devuelve su MD5. */
    private static String copiarAUri(Context ctx, File origen, Uri destino, Escucha e) throws Exception {
        MessageDigest md = MessageDigest.getInstance("MD5");
        long total = origen.length();
        try (InputStream in = new FileInputStream(origen);
             OutputStream out = ctx.getContentResolver().openOutputStream(destino, "wt")) {
            if (out == null) {
                throw new IOException(Idioma.t("No pude escribir en el destino elegido.", "Could not write to the chosen destination."));
            }
            byte[] buf = new byte[1 << 20];
            long hecho = 0;
            long ultimo = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                md.update(buf, 0, n);
                hecho += n;
                if (hecho - ultimo >= (4L << 20)) {
                    e.progreso(hecho, total);
                    ultimo = hecho;
                }
            }
            out.flush();
            e.progreso(total, total);
        }
        return hex(md.digest());
    }

    /** True si la zona entre 1.966.081 y 109.051.904 (la que el parche de compatibilidad deja a cero) ya esta a cero. */
    private static boolean zonaDeCeros(File f) throws IOException {
        final long ini = 1966081L;
        final long fin = 109051904L;
        try (RandomAccessFile r = new RandomAccessFile(f, "r")) {
            if (r.length() < fin) {
                return false;
            }
            r.seek(ini);
            byte[] buf = new byte[1 << 20];
            long pos = ini;
            while (pos < fin) {
                int n = (int) Math.min(buf.length, fin - pos);
                r.readFully(buf, 0, n);
                for (int i = 0; i < n; i++) {
                    if (buf[i] != 0) {
                        return false;
                    }
                }
                pos += n;
            }
        }
        return true;
    }

    private static String md5De(File f, Escucha e) throws Exception {
        MessageDigest md = MessageDigest.getInstance("MD5");
        long total = f.length();
        try (InputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[1 << 20];
            long hecho = 0;
            long ultimo = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                md.update(buf, 0, n);
                hecho += n;
                if (hecho - ultimo >= (16L << 20)) {
                    e.progreso(hecho, total);
                    ultimo = hecho;
                }
            }
        }
        return hex(md.digest());
    }

    private static String valorDe(String texto, String clave) {
        if (texto == null) {
            return null;
        }
        int i = texto.indexOf(clave);
        if (i < 0) {
            return null;
        }
        int ini = i + clave.length();
        int fin = ini;
        while (fin < texto.length() && !Character.isWhitespace(texto.charAt(fin))) {
            fin++;
        }
        return texto.substring(ini, fin);
    }

    private static long tamano(Context ctx, Uri u) {
        try (android.database.Cursor c = ctx.getContentResolver().query(u,
                new String[]{android.provider.OpenableColumns.SIZE}, null, null, null)) {
            if (c != null && c.moveToFirst() && !c.isNull(0)) {
                return c.getLong(0);
            }
        } catch (Exception ex) {
            // desconocido
        }
        return -1;
    }

    private static List<String> leerChecksums(File config) {
        List<String> r = new ArrayList<>();
        try {
            if (!config.exists()) {
                return r;
            }
            String s = new String(leerArchivo(config), StandardCharsets.UTF_8);
            Matcher bloque = Pattern.compile("\"iso_checksum\"\\s*:\\s*\\[(.*?)\\]", Pattern.DOTALL).matcher(s);
            if (bloque.find()) {
                Matcher h = Pattern.compile("[0-9a-fA-F]{32}").matcher(bloque.group(1));
                while (h.find()) {
                    r.add(h.group().toLowerCase());
                }
            }
        } catch (IOException ex) {
            // sin checksums
        }
        return r;
    }

    private static byte[] leerArchivo(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                bo.write(buf, 0, n);
            }
            return bo.toByteArray();
        }
    }

    private static void escribirArchivo(File f, byte[] datos) throws IOException {
        try (OutputStream out = new FileOutputStream(f)) {
            out.write(datos);
        }
    }

    private static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) {
            sb.append(String.format("%02x", x & 0xFF));
        }
        return sb.toString();
    }

    private static void borrar(File f) {
        if (f.exists()) {
            f.delete();
        }
    }

    /** Borra todo el contenido de la carpeta de trabajo. */
    static void limpiar(File dir) {
        File[] fs = dir.listFiles();
        if (fs != null) {
            for (File f : fs) {
                f.delete();
            }
        }
    }
}
