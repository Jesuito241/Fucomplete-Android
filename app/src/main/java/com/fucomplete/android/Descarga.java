package com.fucomplete.android;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.zip.ZipFile;

/**
 * Descarga el zip oficial de FUComplete desde las publicaciones de sus autores en GitHub.
 * La app no incluye ni redistribuye FUComplete. El zip se guarda para las siguientes veces.
 */
final class Descarga {

    private static final String API =
            "https://api.github.com/repos/FUComplete/Patch/releases/tags/";
    private static final String API_ULTIMA =
            "https://api.github.com/repos/FUComplete/Patch/releases/latest";

    private Descarga() {
    }

    static File carpeta(Context ctx) {
        return new File(ctx.getFilesDir(), "fuc");
    }

    /** True si los archivos de FUComplete ya estan guardados en el movil. */
    static boolean lista(Context ctx) {
        return new File(carpeta(ctx), "lista").exists();
    }

    /**
     * Deja FUC.xdelta, compat.xdelta y config.json guardados de forma permanente.
     * Descarga el zip oficial, saca lo necesario y borra el zip.
     */
    static synchronized void preparar(Context ctx, IsoPatcher.Escucha e) throws IOException {
        if (lista(ctx)) {
            return;
        }
        File dir = carpeta(ctx);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException(Idioma.t("No pude crear la carpeta de FUComplete.", "Could not create the FUComplete folder."));
        }
        File zip = obtener(ctx, e);
        String[] rutas = {"res/patches/FUC.xdelta", "res/patches/compat.xdelta", "res/config.json"};
        try (ZipFile z = new ZipFile(zip)) {
            for (String ruta : rutas) {
                java.util.zip.ZipEntry en = z.getEntry(ruta);
                if (en == null) {
                    throw new IOException(Idioma.t("Al zip le falta ", "The zip is missing ") + ruta);
                }
                File destino = new File(dir, ruta.substring(ruta.lastIndexOf('/') + 1));
                try (InputStream in = z.getInputStream(en);
                     OutputStream out = new FileOutputStream(destino)) {
                    byte[] buf = new byte[1 << 16];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                    }
                }
            }
        }
        if (!new File(dir, "lista").createNewFile()) {
            throw new IOException(Idioma.t("No pude guardar FUComplete.", "Could not save FUComplete."));
        }
        zip.delete();
    }

    private static File obtener(Context ctx, IsoPatcher.Escucha e) throws IOException {
        File destino = new File(ctx.getFilesDir(), "FUComplete_1.4.0.zip");
        if (destino.exists() && valido(destino)) {
            return destino;
        }
        File parcial = new File(ctx.getFilesDir(), "FUComplete.parcial");
        try {
            JSONObject publicacion;
            try {
                publicacion = leerJson(API + "v1.4.0");
            } catch (IOException sinEtiqueta) {
                publicacion = leerJson(API_ULTIMA);
            }
            JSONArray archivos = publicacion.getJSONArray("assets");
            String url = null;
            long tam = 0;
            for (int i = 0; i < archivos.length(); i++) {
                JSONObject a = archivos.getJSONObject(i);
                String nombre = a.getString("name").toLowerCase();
                if (nombre.startsWith("fucomplete") && nombre.endsWith(".zip")) {
                    url = a.getString("browser_download_url");
                    tam = a.optLong("size", 0);
                    break;
                }
            }
            if (url == null) {
                throw new IOException(Idioma.t("la publicación no tiene el zip de FUComplete", "the release has no FUComplete zip"));
            }
            HttpURLConnection c = abrir(url);
            try (InputStream in = c.getInputStream();
                 OutputStream out = new FileOutputStream(parcial)) {
                byte[] buf = new byte[1 << 16];
                long hecho = 0;
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    hecho += n;
                    e.progreso(hecho, tam);
                }
                if (tam > 0 && hecho != tam) {
                    throw new IOException(Idioma.t("la descarga quedó incompleta", "the download is incomplete"));
                }
            } finally {
                c.disconnect();
            }
            if (!valido(parcial)) {
                throw new IOException(Idioma.t("el zip descargado no contiene FUC.xdelta", "the downloaded zip has no FUC.xdelta"));
            }
            destino.delete();
            if (!parcial.renameTo(destino)) {
                throw new IOException(Idioma.t("no pude guardar el zip", "could not save the zip"));
            }
            return destino;
        } catch (Exception ex) {
            parcial.delete();
            throw new IOException(Idioma.t("No pude descargar FUComplete (", "Could not download FUComplete (") + ex.getMessage()
                    + Idioma.t("). Revisa tu internet y el espacio libre.", "). Check your internet and free space."));
        }
    }

    private static boolean valido(File zip) {
        try (ZipFile z = new ZipFile(zip)) {
            return z.getEntry("res/patches/FUC.xdelta") != null;
        } catch (IOException ex) {
            return false;
        }
    }

    private static HttpURLConnection abrir(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(30000);
        c.setReadTimeout(60000);
        c.setRequestProperty("User-Agent", "FUComplete-Android");
        if (c.getResponseCode() != 200) {
            int codigo = c.getResponseCode();
            c.disconnect();
            throw new IOException(Idioma.t("el servidor respondió ", "the server answered ") + codigo);
        }
        return c;
    }

    private static JSONObject leerJson(String url) throws IOException {
        HttpURLConnection c = abrir(url);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                o.write(buf, 0, n);
            }
            return new JSONObject(o.toString("UTF-8"));
        } catch (org.json.JSONException ex) {
            throw new IOException(Idioma.t("respuesta no válida de GitHub", "invalid GitHub response"));
        } finally {
            c.disconnect();
        }
    }
}
