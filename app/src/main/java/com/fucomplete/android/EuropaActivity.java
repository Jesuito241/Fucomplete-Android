package com.fucomplete.android;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.view.WindowManager;
import android.widget.*;
import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.security.MessageDigest;
import java.util.*;

/** Parcheador de la versión europea (ULES01213). Los datos están en assets/eu. */
public class EuropaActivity extends Activity {
    private Uri iso, eboot;
    private TextView estado;
    private Button parchear;
    private final List<String> titulos = new ArrayList<>();
    private final List<List<String[]>> valores = new ArrayList<>();
    private final List<Spinner> selectores = new ArrayList<>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(32, 48, 32, 48);
        ScrollView sv = new ScrollView(this);
        sv.addView(col);
        setContentView(sv);
        texto(col, "Versión europea (ULES01213)");
        boton(col, "1. Elegir ISO europea original", 1);
        boton(col, "2. Elegir EBOOT descifrado (volcado de PPSSPP)", 2);
        try {
            for (String l : lineas("eu/opciones.txt")) {
                if (l.startsWith("[")) {
                    titulos.add(l.substring(1, l.length() - 1));
                    valores.add(new ArrayList<>());
                } else if (l.contains("=")) {
                    valores.get(valores.size() - 1).add(l.split("=", 2));
                }
            }
        } catch (IOException e) { throw new IllegalStateException(e); }
        for (int i = 0; i < titulos.size(); i++) {
            texto(col, titulos.get(i));
            List<String> nombres = new ArrayList<>();
            for (String[] v : valores.get(i)) nombres.add(v[0]);
            Spinner s = new Spinner(this);
            s.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, nombres));
            col.addView(s);
            selectores.add(s);
        }
        parchear = boton(col, "3. Crear ISO parcheada", 3);
        estado = texto(col, "");
    }

    private TextView texto(LinearLayout col, String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(16);
        v.setPadding(0, 24, 0, 8);
        col.addView(v);
        return v;
    }

    private Button boton(LinearLayout col, String t, int codigo) {
        Button v = new Button(this);
        v.setText(t);
        col.addView(v);
        v.setOnClickListener(x -> {
            if (codigo == 3 && (iso == null || eboot == null)) {
                estado.setText("Elige primero la ISO y el EBOOT.");
                return;
            }
            Intent i = new Intent(codigo == 3 ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/octet-stream");
            if (codigo == 3) i.putExtra(Intent.EXTRA_TITLE, "MHFU_EU_FU.iso");
            else i.setType("*/*");
            startActivityForResult(i, codigo);
        });
        return v;
    }

    @Override protected void onActivityResult(int codigo, int res, Intent d) {
        if (res != RESULT_OK || d == null || d.getData() == null) return;
        Uri u = d.getData();
        if (codigo == 1) iso = u;
        else if (codigo == 2) eboot = u;
        else { crear(u); return; }
        estado.setText(codigo == 1 ? "ISO elegida" : "EBOOT elegido");
    }

    private List<String> lineas(String nombre) throws IOException {
        List<String> r = new ArrayList<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(getAssets().open(nombre), "UTF-8"))) {
            for (String l; (l = in.readLine()) != null; ) r.add(l.trim());
        }
        return r;
    }

    private void crear(Uri salida) {
        List<String> elegidos = new ArrayList<>();
        for (int i = 0; i < selectores.size(); i++) {
            String[] v = valores.get(i).get(selectores.get(i).getSelectedItemPosition());
            if (!v[1].isEmpty()) Collections.addAll(elegidos, v[1].split(","));
        }
        parchear.setEnabled(false);
        estado.setText("Creando ISO… no cierres la app.");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        new Thread(() -> {
            String m;
            try {
                parchear(salida, elegidos);
                m = "Listo: ISO creada.";
            } catch (Exception e) {
                m = "Error: " + e.getMessage();
            }
            String fin = m;
            runOnUiThread(() -> {
                estado.setText(fin);
                parchear.setEnabled(true);
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }).start();
    }

    private void parchear(Uri salida, List<String> opciones) throws Exception {
        if (salida.equals(iso)) throw new IOException("la salida no puede ser la ISO original");
        byte[] eb;
        try (InputStream in = getContentResolver().openInputStream(eboot)) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            for (int n; (n = in.read(buf)) > 0 && o.size() < 4000000; ) o.write(buf, 0, n);
            eb = o.toByteArray();
        }
        List<String> parche = lineas("eu/parche.txt");
        if (!md5(eb).equals(parche.get(0).substring(4)))
            throw new IOException("ese no es el EBOOT europeo descifrado");
        String md5Iso = parche.get(1).substring(8);
        List<String> todos = new ArrayList<>(parche.subList(2, parche.size()));
        todos.addAll(opciones);
        for (String l : todos) {
            if (l.isEmpty()) continue;
            String[] p = l.split(":");
            int pos = Integer.parseInt(p[0], 16);
            for (int i = 0; i < p[1].length(); i += 2)
                eb[pos + i / 2] = (byte) Integer.parseInt(p[1].substring(i, i + 2), 16);
        }
        try (ParcelFileDescriptor fd = getContentResolver().openFileDescriptor(iso, "r");
             FileChannel c = new FileInputStream(fd.getFileDescriptor()).getChannel()) {
            ByteBuffer pvd = leer(c, 16 * 2048L, 2048);
            long lba = pvd.getInt(158), tam = pvd.getInt(166);
            for (String nombre : new String[]{"PSP_GAME", "SYSDIR", "EBOOT.BIN"}) {
                ByteBuffer d = leer(c, lba * 2048, (int) tam);
                boolean hallado = false;
                for (int i = 0; i < tam && !hallado; ) {
                    int n = d.get(i) & 255;
                    if (n == 0) { i = (i / 2048 + 1) * 2048; continue; }
                    String s = new String(d.array(), i + 33, d.get(i + 32) & 255, "US-ASCII").split(";")[0];
                    if (s.equals(nombre)) {
                        lba = d.getInt(i + 2);
                        tam = d.getInt(i + 10);
                        hallado = true;
                    }
                    i += n;
                }
                if (!hallado) throw new IOException("no es una ISO de PSP válida");
            }
            if (tam != eb.length || !md5(leer(c, lba * 2048, (int) tam).array()).equals(md5Iso))
                throw new IOException("la ISO no es la europea original");
            long ini = lba * 2048, pos = 0, total = c.size();
            try (OutputStream out = getContentResolver().openOutputStream(salida, "wt")) {
                byte[] buf = new byte[1 << 20];
                while (pos < total) {
                    int n = c.read(ByteBuffer.wrap(buf), pos);
                    if (n <= 0) throw new IOException("lectura incompleta");
                    long a = Math.max(pos, ini), z = Math.min(pos + n, ini + eb.length);
                    if (a < z) System.arraycopy(eb, (int) (a - ini), buf, (int) (a - pos), (int) (z - a));
                    out.write(buf, 0, n);
                    pos += n;
                }
            }
        }
    }

    private static ByteBuffer leer(FileChannel c, long pos, int n) throws IOException {
        ByteBuffer b = ByteBuffer.allocate(n).order(ByteOrder.LITTLE_ENDIAN);
        while (b.hasRemaining())
            if (c.read(b, pos + b.position()) < 0) throw new IOException("lectura incompleta");
        return b;
    }

    private static String md5(byte[] d) throws Exception {
        StringBuilder s = new StringBuilder();
        for (byte x : MessageDigest.getInstance("MD5").digest(d)) s.append(String.format("%02x", x & 255));
        return s.toString();
    }
}
