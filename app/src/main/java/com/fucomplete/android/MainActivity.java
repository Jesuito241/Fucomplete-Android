package com.fucomplete.android;

import android.app.Activity;
import android.Manifest;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.documentfile.provider.DocumentFile;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * FUComplete Android v1.1.
 * Pestana ISO: parchea la ISO de MHP2G con FUComplete.
 * Pestanas Ajustes y Mods: editan CONFIG.BIN y NATIVEPSP en PSP/SAVEDATA/FUCDAT de PPSSPP.
 */
public class MainActivity extends Activity {

    private static final int REQ_CARPETA = 1;
    private static final int REQ_MODS = 2;
    private static final int REQ_ISO = 3;
    private static final int REQ_SALIDA = 5;
    private static final int REQ_NOTI = 6;
    private static final int TAM_FILE_BIN = 826;
    // Archivos que crea el propio juego (audio Dos): no se ofrecen para quitar.
    private static final String[] PROTEGIDOS = {"6552", "6553", "6554", "6555", "6566", "6571"};

    private SharedPreferences prefs;
    private int tema;
    private int cFondo, cTarjeta, cBorde, cBoton, cSel, cAcento, cTexto, cSub, cBotonTexto;

    private final Map<String, String> nombreAId = new HashMap<>();
    private final Map<String, String> minusculaAId = new HashMap<>();
    private final Map<String, String> idARuta = new HashMap<>();

    private byte[] config = new byte[64];
    private DocumentFile fucdat;
    private String errorCarpeta = Idioma.t("Aún no has elegido ninguna carpeta.", "You have not picked a folder yet.");

    // Interfaz
    private LinearLayout tarjetaCarpeta, panelIso, panelAjustes, panelMods;
    private Button[] pestanas;
    private TextView tvCarpeta, tvAjustes, tvMods;
    private Button btnGuardar, btnAnadir;
    private LinearLayout panelBloqueo, listaMods, listaPlugins;
    private TextView tvBloqueo;
    private Opciones.Opcion[] opciones;
    private DocumentFile psp;
    private Button[] btnOpcion;

    // Pestana ISO
    private Button btnElegirIso, btnElegirSalida, btnParchear, btnLimpiar;
    private TextView tvIso, tvSalida, tvEtapa;
    private ProgressBar barra;
    private Uri isoUri, salidaUri;
    private String isoNombre;
    private boolean esperandoPermisoNoti = false;
    private boolean ultimoOcupado = false;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable refresco = new Runnable() {
        @Override
        public void run() {
            refrescarEstadoIso();
            ui.postDelayed(this, 500);
        }
    };

    // ------------------------------------------------------------------
    // Ciclo de vida
    // ------------------------------------------------------------------
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("fuc", MODE_PRIVATE);
        tema = prefs.getInt("tema", 0);
        Idioma.cargar(this);
        boolean oscuro = tema == 0;
        cFondo = oscuro ? 0xFF000000 : 0xFFF4F4F6;
        cTarjeta = oscuro ? 0xFF0E0E0E : 0xFFFFFFFF;
        cBorde = oscuro ? 0xFF262626 : 0xFFD8D8DE;
        cBoton = oscuro ? 0xFF1F1F1F : 0xFFE6E6EB;
        cSel = oscuro ? 0xFF3A3A3A : 0xFFCBD9E4;
        cAcento = oscuro ? 0xFF2F4858 : 0xFFA9C8E0;
        cTexto = oscuro ? 0xFFE6E6E6 : 0xFF161616;
        cSub = oscuro ? 0xFF9A9A9A : 0xFF5C5C62;
        cBotonTexto = cTexto;

        cargarListaDeArchivos();
        cargarConfigPorDefecto();
        cargarSelecciones();
        construirUi();
        getWindow().setStatusBarColor(cFondo);
        getWindow().setNavigationBarColor(cFondo);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(cFondo));
        if (tema != 0) {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                    | (Build.VERSION.SDK_INT >= 26 ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));
        }
        refrescarDesdeCarpeta();
        actualizarPasosIso();
        if (!Descarga.lista(this)) {
            descargarFucomplete();
        }
    }

    /** Primer arranque: descarga FUComplete con un aviso que no se puede saltar. */
    private void descargarFucomplete() {
        final android.app.AlertDialog aviso = new android.app.AlertDialog.Builder(this)
                .setTitle(Idioma.t("Descargando FUComplete", "Downloading FUComplete"))
                .setMessage(Idioma.t("Espera, por favor. Solo se hace la primera vez.", "Please wait. This only happens the first time."))
                .setCancelable(false)
                .create();
        aviso.show();
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        new Thread(() -> {
            String error = null;
            try {
                Descarga.preparar(getApplicationContext(), new IsoPatcher.Escucha() {
                    private long ultimo;

                    @Override
                    public void paso(int n, int total, String texto) {
                    }

                    @Override
                    public void progreso(long hecho, long total) {
                        long ahora = System.currentTimeMillis();
                        if (total > 0 && ahora - ultimo > 500) {
                            ultimo = ahora;
                            String t = Idioma.t("Espera, por favor. Solo se hace la primera vez.\n\n", "Please wait. This only happens the first time.\n\n")
                                    + (hecho / 1048576) + " / " + (total / 1048576) + " MB";
                            ui.post(() -> aviso.setMessage(t));
                        }
                    }
                });
            } catch (Exception ex) {
                error = ex.getMessage();
            }
            final String fallo = error;
            ui.post(() -> {
                if (isDestroyed()) {
                    return;
                }
                aviso.dismiss();
                getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                if (fallo != null) {
                    new android.app.AlertDialog.Builder(this)
                            .setTitle(Idioma.t("No se pudo descargar", "Download failed"))
                            .setMessage(fallo)
                            .setCancelable(false)
                            .setPositiveButton(Idioma.t("Reintentar", "Retry"), (d, w) -> descargarFucomplete())
                            .setNegativeButton(Idioma.t("Cerrar", "Close"), (d, w) -> finish())
                            .show();
                }
            });
        }).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        ui.post(refresco);
    }

    @Override
    protected void onPause() {
        ui.removeCallbacks(refresco);
        super.onPause();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTI && esperandoPermisoNoti) {
            esperandoPermisoNoti = false;
            lanzarServicio();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) {
            return;
        }
        if (requestCode == REQ_CARPETA) {
            Uri u = data.getData();
            if (u == null) {
                return;
            }
            try {
                getContentResolver().takePersistableUriPermission(u,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            } catch (Exception e) {
                // si falla, se intenta usar igualmente
            }
            prefs.edit().putString("tree", u.toString()).apply();
            refrescarDesdeCarpeta();
        } else if (requestCode == REQ_MODS) {
            List<Uri> uris = new ArrayList<>();
            ClipData clip = data.getClipData();
            if (clip != null) {
                for (int i = 0; i < clip.getItemCount(); i++) {
                    uris.add(clip.getItemAt(i).getUri());
                }
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            instalarMods(uris);
        } else if (requestCode == REQ_ISO) {
            isoUri = data.getData();
            isoNombre = nombreDe(isoUri);
            recordar(isoUri);
            guardarSelecciones();
            actualizarPasosIso();
        } else if (requestCode == REQ_SALIDA) {
            salidaUri = data.getData();
            recordar(salidaUri);
            guardarSelecciones();
            actualizarPasosIso();
        }
    }

    // ------------------------------------------------------------------
    // Interfaz
    // ------------------------------------------------------------------
    private void construirUi() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(cFondo);
        sv.setFillViewport(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(20), dp(16), dp(32));
        sv.addView(col, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Cabecera: titulo, idioma, GitHub y tema
        LinearLayout cab = fila();
        cab.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titulos = new LinearLayout(this);
        titulos.setOrientation(LinearLayout.VERTICAL);
        titulos.addView(texto("FUComplete", 22, cTexto, true));
        titulos.addView(texto("Android v1.7", 12, cSub, false));
        cab.addView(titulos, peso());
        cabecera(cab, Idioma.en ? "EN" : "ES", v -> {
            prefs.edit().putString("idioma", Idioma.en ? "es" : "en").apply();
            recreate();
        });
        cabecera(cab, "GitHub", v -> creditos());
        cabecera(cab, tema == 0 ? "\u2600" : "\u263E", v -> {
            prefs.edit().putInt("tema", tema == 0 ? 1 : 0).apply();
            recreate();
        });
        add(col, cab, 0);

        LinearLayout filaP = fila();
        String[] nombres = {"ISO", Idioma.t("Mejoras", "Upgrades"), "Mods"};
        pestanas = new Button[3];
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            Button b = chico(nombres[i]);
            b.setOnClickListener(v -> mostrarPestana(idx));
            LinearLayout.LayoutParams lp = peso();
            lp.leftMargin = i == 0 ? 0 : dp(6);
            filaP.addView(b, lp);
            pestanas[i] = b;
        }
        add(col, filaP, 16);

        // Bloqueo: sin permiso a la carpeta PSP no hay mejoras ni mods
        panelBloqueo = tarjeta();
        panelBloqueo.addView(texto("\uD83D\uDD12 " + Idioma.t("Bloqueado", "Locked"), 18, cTexto, true));
        add(panelBloqueo, texto(Idioma.t(
                "¿Por qué? Las mejoras y los mods se guardan dentro de la carpeta PSP de PPSSPP, y Android no deja a la app tocarla hasta que tú le des permiso. Toca el botón, elige tu carpeta PSP y acepta.",
                "Why? Upgrades and mods are stored inside the PPSSPP PSP folder, and Android will not let the app touch it until you allow it. Tap the button, pick your PSP folder and accept."), 13, cSub, false), 6);
        tvBloqueo = texto("", 13, cTexto, false);
        add(panelBloqueo, tvBloqueo, 10);
        Button permiso = botonPrimario(Idioma.t("Dar permiso a la carpeta PSP", "Allow access to the PSP folder"));
        permiso.setOnClickListener(v -> pedirCarpeta());
        add(panelBloqueo, permiso, 12);
        add(col, panelBloqueo, 12);

        tarjetaCarpeta = tarjeta();
        tvCarpeta = texto("", 13, cSub, false);
        add(tarjetaCarpeta, tvCarpeta, 0);
        LinearLayout filaC = fila();
        Button btnCarpeta = chico(Idioma.t("Cambiar carpeta", "Change folder"));
        btnCarpeta.setOnClickListener(v -> pedirCarpeta());
        filaC.addView(btnCarpeta, peso());
        Button btnPpsspp = chico(Idioma.t("Abrir PPSSPP", "Open PPSSPP"));
        btnPpsspp.setOnClickListener(v -> abrirPpsspp());
        LinearLayout.LayoutParams lpP = peso();
        lpP.leftMargin = dp(6);
        filaC.addView(btnPpsspp, lpP);
        add(tarjetaCarpeta, filaC, 8);
        add(col, tarjetaCarpeta, 12);

        panelIso = construirPanelIso();
        add(col, panelIso, 12);

        // Mejoras
        panelAjustes = new LinearLayout(this);
        panelAjustes.setOrientation(LinearLayout.VERTICAL);
        LinearLayout vida = tarjeta();
        vida.addView(texto(Idioma.t("Mejoras de vida (plugins)", "Quality of life (plugins)"), 16, cTexto, true));
        add(vida, texto(Idioma.t("Se instalan en PSP/PLUGINS. En PPSSPP activa Ajustes > Sistema > Activar plugins y reinicia el juego. Solo para la versión japonesa (ULJM05500).",
                "Installed into PSP/PLUGINS. In PPSSPP turn on Settings > System > Enable plugins and restart the game. Japanese version only (ULJM05500)."), 12, cSub, false), 4);
        listaPlugins = new LinearLayout(this);
        listaPlugins.setOrientation(LinearLayout.VERTICAL);
        add(vida, listaPlugins, 0);
        add(panelAjustes, vida, 0);

        LinearLayout tex = tarjeta();
        tex.addView(texto(Idioma.t("Iconos HD del mapa", "HD map icons"), 16, cTexto, true));
        add(tex, texto(Idioma.t("Iconos de VTStudio. Se copian a PSP/TEXTURES/ULJM05500 sin borrar tus otras texturas. En PPSSPP activa Reemplazar texturas.",
                "Icons by VTStudio. Copied to PSP/TEXTURES/ULJM05500 without deleting your other textures. Turn on Replace textures in PPSSPP."), 12, cSub, false), 4);
        Button bTex = chico(Idioma.t("Instalar iconos", "Install icons"));
        bTex.setOnClickListener(v -> instalarIconos(bTex));
        add(tex, bTex, 8);
        Button bQuitar = chico(Idioma.t("Quitar iconos", "Remove icons"));
        bQuitar.setOnClickListener(v -> quitarIconos(bQuitar));
        add(tex, bQuitar, 6);
        add(panelAjustes, tex, 12);

        LinearLayout juego = tarjeta();
        juego.addView(texto(Idioma.t("Mejoras del juego", "Game upgrades"), 16, cTexto, true));
        opciones = Opciones.lista();
        btnOpcion = new Button[opciones.length];
        for (int i = 0; i < opciones.length; i++) {
            final int idx = i;
            Opciones.Opcion o = opciones[i];
            add(juego, texto(o.titulo, 15, cTexto, true), 16);
            add(juego, texto(o.desc, 12, cSub, false), 2);
            btnOpcion[i] = chico("");
            btnOpcion[i].setOnClickListener(v -> elegirValor(idx));
            add(juego, btnOpcion[i], 6);
        }
        btnGuardar = botonPrimario(Idioma.t("Guardar mejoras", "Save upgrades"));
        btnGuardar.setOnClickListener(v -> guardarAjustes());
        add(juego, btnGuardar, 18);
        tvAjustes = texto("", 13, cSub, false);
        add(juego, tvAjustes, 8);
        add(panelAjustes, juego, 12);
        add(col, panelAjustes, 12);

        // Mods
        panelMods = tarjeta();
        panelMods.addView(texto("File Replacer", 15, cTexto, true));
        add(panelMods, texto(Idioma.t("Añade archivos con el nombre original del juego (por ejemplo f_reg007.pac), o un .zip con varios archivos o plugins. Abajo puedes desactivarlos o borrarlos.",
                "Add files with their original game name (for example f_reg007.pac), or a .zip with several files or plugins. Below you can disable or delete them."), 12, cSub, false), 2);
        btnAnadir = botonPrimario(Idioma.t("Añadir mod", "Add mod"));
        btnAnadir.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            startActivityForResult(i, REQ_MODS);
        });
        add(panelMods, btnAnadir, 12);
        tvMods = texto("", 13, cSub, false);
        add(panelMods, tvMods, 8);
        listaMods = new LinearLayout(this);
        listaMods.setOrientation(LinearLayout.VERTICAL);
        add(panelMods, listaMods, 4);
        add(col, panelMods, 12);

        setContentView(sv);
    }

    private LinearLayout fila() {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.HORIZONTAL);
        return f;
    }

    private LinearLayout.LayoutParams peso() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private Button chico(String s) {
        Button b = boton(s);
        b.setAllCaps(false);
        return b;
    }

    private void cabecera(LinearLayout cab, String s, View.OnClickListener alTocar) {
        Button b = chico(s);
        b.setMinWidth(dp(44));
        b.setMinimumWidth(dp(44));
        b.setPadding(dp(8), 0, dp(8), 0);
        b.setOnClickListener(alTocar);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(6);
        cab.addView(b, lp);
    }

    private void creditos() {
        dialogo()
                .setTitle(Idioma.t("Créditos", "Credits"))
                .setMessage(Idioma.t("Desarrollador: Jesuito241\nDesarrollado por: ZaxProject Community\n\nGracias a FUComplete (github.com/FUComplete), y según sus créditos a: ",
                        "Developer: Jesuito241\nDeveloped by: ZaxProject Community\n\nThanks to FUComplete (github.com/FUComplete) and, per its credits, to: ")
                        + "Hairo, Rozalin, ShadyFigure, Codestation, Svanheulen, AsteriskAmpersand, Yuzucchi, SilverJolteon, Fallingferret, Abbanon, 6thQuill, RecitalMode, Mr.Madness, Silvris, Miralis, Dave uRrr, MHModding Discord & Capcom."
                        + Idioma.t("\n\nPlugins: Romuleto\nIconos HD del mapa: VTStudio\nNúmeros de daño: mhfu_damage_numbers (su autor original)\nCámara de objetivo: mhfu_target_camera (su autor original)\nxdelta3 y XZ for Java",
                        "\n\nPlugins: Romuleto\nHD map icons: VTStudio\nDamage numbers: mhfu_damage_numbers (its original author)\nTarget camera: mhfu_target_camera (its original author)\nxdelta3 and XZ for Java"))
                .setPositiveButton(Idioma.t("Abrir mi GitHub", "Open GitHub"), (d, w) -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Jesuito241")));
                    } catch (Exception e) {
                        Toast.makeText(this, "github.com/Jesuito241", Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(Idioma.t("Cerrar", "Close"), null)
                .show();
    }

    private void pedirCarpeta() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
        startActivityForResult(i, REQ_CARPETA);
    }

    private LinearLayout construirPanelIso() {
        LinearLayout p = tarjeta();
        p.addView(texto(Idioma.t("Parchear ISO con FUComplete", "Patch ISO with FUComplete"), 15, cTexto, true));
        add(p, texto(Idioma.t("ISO japonesa de MHP2G o FUComplete en inglés (1.4.0). Necesitas unos 2,3 GB libres.", "Japanese MHP2G ISO or English FUComplete (1.4.0). You need about 2.3 GB free."), 12, cSub, false), 2);

        btnElegirIso = boton(Idioma.t("1. Elegir ISO de MHP2G", "1. Choose MHP2G ISO"));
        btnElegirIso.setAllCaps(false);
        btnElegirIso.setOnClickListener(v -> elegirArchivo(REQ_ISO));
        add(p, btnElegirIso, 8);
        tvIso = texto("", 12, cSub, false);
        add(p, tvIso, 4);

        add(p, texto(Idioma.t("Idioma del juego", "Game language"), 13, cTexto, false), 8);
        LinearLayout filaI = fila();
        final Button bIng = chico("English");
        final Button bEsp = chico("Español");
        final Runnable pintar = () -> {
            boolean es = prefs.getBoolean("espanol", true);
            bIng.setBackground(fondoRedondo(es ? cBoton : cAcento, 8));
            bEsp.setBackground(fondoRedondo(es ? cAcento : cBoton, 8));
            bIng.setText(es ? "English" : "\u2713 English");
            bEsp.setText(es ? "\u2713 Español" : "Español");
        };
        bIng.setOnClickListener(v -> { prefs.edit().putBoolean("espanol", false).apply(); pintar.run(); });
        bEsp.setOnClickListener(v -> { prefs.edit().putBoolean("espanol", true).apply(); pintar.run(); });
        pintar.run();
        filaI.addView(bIng, peso());
        LinearLayout.LayoutParams lpE = peso();
        lpE.leftMargin = dp(6);
        filaI.addView(bEsp, lpE);
        add(p, filaI, 4);

        final android.content.SharedPreferences mej = getSharedPreferences("mejoras", MODE_PRIVATE);
        add(p, texto(Idioma.t("Extras (elige antes de parchear)", "Extras (choose before patching)"), 13, cTexto, false), 8);
        String[][] extrasIso = {
                {"box999", Idioma.t("Cofre de 999 espacios", "999-slot item box"),
                        Idioma.t("Queda fijo en la ISO. Si después usas una ISO sin esto con la misma partida, podrías perder objetos: haz copia de tu partida.",
                                "Permanent in the ISO. If you later use an ISO without it on the same save, you could lose items: back up your save.")},
                {"nodos", Idioma.t("Indicadores de puntos de recolección", "Gathering node indicators"),
                        Idioma.t("Marca en pantalla dónde recolectar. No actives además su truco CWCheat.",
                                "Marks gathering spots on screen. Do not also enable its CWCheat code.")}};
        for (final String[] x : extrasIso) {
            android.widget.CheckBox c = new android.widget.CheckBox(this);
            c.setText(x[1]);
            c.setTextColor(cTexto);
            c.setChecked(mej.getBoolean(x[0], false));
            c.setOnCheckedChangeListener((v, on) -> mej.edit().putBoolean(x[0], on).apply());
            add(p, c, 4);
            add(p, texto(x[2], 12, cSub, false), 0);
        }

        btnElegirSalida = boton(Idioma.t("2. Elegir dónde guardar", "2. Choose where to save"));
        btnElegirSalida.setAllCaps(false);
        btnElegirSalida.setOnClickListener(v -> elegirSalida());
        add(p, btnElegirSalida, 8);
        tvSalida = texto("", 12, cSub, false);
        add(p, tvSalida, 4);

        btnLimpiar = boton(Idioma.t("Borrar archivos temporales", "Delete temporary files"));
        btnLimpiar.setAllCaps(false);
        btnLimpiar.setOnClickListener(v -> {
            IsoPatcher.limpiar(carpetaTrabajo());
            tvEtapa.setText(Idioma.t("Archivos temporales borrados.", "Temporary files deleted."));
        });
        add(p, btnLimpiar, 8);

        btnParchear = botonPrimario(Idioma.t("Parchear", "Patch"));
        btnParchear.setOnClickListener(v -> iniciarParche());
        add(p, btnParchear, 8);

        barra = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        barra.setMax(1000);
        barra.setProgressTintList(ColorStateList.valueOf(0xFF7C9AB5));
        barra.setProgressBackgroundTintList(ColorStateList.valueOf(cBorde));
        add(p, barra, 12);
        tvEtapa = texto("", 13, cTexto, false);
        add(p, tvEtapa, 6);

        return p;
    }

    private void mostrarPestana(int t) {
        prefs.edit().putInt("pestana", t).apply();
        panelIso.setVisibility(t == 0 ? View.VISIBLE : View.GONE);
        panelAjustes.setVisibility(t == 1 ? View.VISIBLE : View.GONE);
        panelMods.setVisibility(t == 2 ? View.VISIBLE : View.GONE);
        boolean libre = psp != null;
        tarjetaCarpeta.setVisibility(t != 0 && libre ? View.VISIBLE : View.GONE);
        panelBloqueo.setVisibility(t != 0 && !libre ? View.VISIBLE : View.GONE);
        if (!libre) {
            panelAjustes.setVisibility(View.GONE);
            panelMods.setVisibility(View.GONE);
        }
        for (int i = 0; i < pestanas.length; i++) {
            pestanas[i].setBackground(fondoRedondo(i == t ? cSel : cBoton, 8));
            pestanas[i].setTypeface(i == t ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView texto(String s, float sp, int color, boolean negrita) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (negrita) {
            t.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return t;
    }

    private GradientDrawable fondoRedondo(int color, int radioDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radioDp));
        return g;
    }

    private Button boton(String s) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(true);
        b.setTextColor(cBotonTexto);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setStateListAnimator(null);
        b.setBackground(fondoRedondo(cBoton, 8));
        return b;
    }

    private Button botonPrimario(String s) {
        Button b = boton(s);
        b.setBackground(fondoRedondo(cAcento, 8));
        return b;
    }

    private LinearLayout tarjeta() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable g = new GradientDrawable();
        g.setColor(cTarjeta);
        g.setCornerRadius(dp(12));
        g.setStroke(dp(1), cBorde);
        l.setBackground(g);
        return l;
    }

    private void add(LinearLayout padre, View v, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topDp);
        padre.addView(v, lp);
    }

    private void habilitar(Button b, boolean on) {
        b.setEnabled(on);
        b.setAlpha(on ? 1f : 0.45f);
    }

    private void decir(final TextView t, final String s) {
        runOnUiThread(() -> t.setText(s));
    }

    private AlertDialog.Builder dialogo() {
        return new AlertDialog.Builder(this, tema == 0 ? AlertDialog.THEME_DEVICE_DEFAULT_DARK
                : AlertDialog.THEME_DEVICE_DEFAULT_LIGHT);
    }

    // ------------------------------------------------------------------
    // Pestana ISO
    // ------------------------------------------------------------------
    private File carpetaTrabajo() {
        File base = getExternalFilesDir(null);
        if (base == null) {
            base = getFilesDir();
        }
        return new File(base, "trabajo");
    }

    private void elegirArchivo(int codigo) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, codigo);
    }

    private void elegirSalida() {
        String base = "MHP2G";
        if (isoNombre != null) {
            int p = isoNombre.lastIndexOf('.');
            base = p > 0 ? isoNombre.substring(0, p) : isoNombre;
        }
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/x-iso9660-image");
        i.putExtra(Intent.EXTRA_TITLE, base + "_FUC.iso");
        startActivityForResult(i, REQ_SALIDA);
    }

    private void actualizarPasosIso() {
        boolean ocupado = PatchState.ejecutando;
        tvIso.setText(isoUri == null ? Idioma.t("Sin elegir", "Not chosen") : "ISO: " + isoNombre);
        tvSalida.setText(salidaUri == null ? Idioma.t("Sin elegir", "Not chosen") : Idioma.t("Se guardará como un archivo nuevo (elegido)", "Will be saved as a new file (chosen)"));
        habilitar(btnElegirIso, !ocupado);
        habilitar(btnElegirSalida, !ocupado);
        habilitar(btnLimpiar, !ocupado);
        habilitar(btnParchear, !ocupado && isoUri != null && salidaUri != null);
    }

    /** Lee el estado del servicio y lo muestra. Se llama cada medio segundo mientras la pantalla esta visible. */
    private void refrescarEstadoIso() {
        boolean ocupado = PatchState.ejecutando;
        if (ocupado) {
            long hecho = PatchState.hecho;
            long total = PatchState.totalBytes;
            String t = Idioma.t("Paso ", "Step ") + PatchState.paso + Idioma.t(" de ", " of ") + PatchState.total + ": " + PatchState.etapa;
            if (total > 0) {
                t += "\n" + (hecho / 1048576) + " / " + (total / 1048576) + " MB ("
                        + (PatchState.progreso / 10) + "%)";
            }
            barra.setProgress(PatchState.progreso);
            tvEtapa.setText(t);
        } else if (PatchState.resultado != null) {
            barra.setProgress(PatchState.terminado && PatchState.resultado.startsWith(Idioma.t("Listo", "Done")) ? 1000 : 0);
            tvEtapa.setText(PatchState.resultado);
        }
        if (ocupado != ultimoOcupado) {
            ultimoOcupado = ocupado;
            actualizarPasosIso();
        }
    }

    private void iniciarParche() {
        if (PatchState.ejecutando || isoUri == null || salidaUri == null) {
            return;
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                && !prefs.getBoolean("noti_preguntado", false)) {
            prefs.edit().putBoolean("noti_preguntado", true).apply();
            esperandoPermisoNoti = true;
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTI);
            return;
        }
        lanzarServicio();
    }

    private void lanzarServicio() {
        if (PatchState.ejecutando || isoUri == null || salidaUri == null) {
            return;
        }
        PatchState.reiniciar();
        barra.setProgress(0);
        tvEtapa.setText(Idioma.t("Empezando...", "Starting..."));
        Intent i = new Intent(this, PatchService.class);
        i.putExtra(PatchService.EXTRA_ISO, isoUri.toString());
        i.putExtra(PatchService.EXTRA_SALIDA, salidaUri.toString());
        List<String> ue = new ArrayList<>();
        List<String> ne = new ArrayList<>();
        if (prefs.getBoolean("espanol", true)) {
            File es = new File(getFilesDir(), "FUC_ES.xdelta");
            try (java.io.InputStream in = getAssets().open("FUC_ES.xdelta");
                 java.io.OutputStream out = new java.io.FileOutputStream(es)) {
                byte[] buf = new byte[1 << 16];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }
            } catch (java.io.IOException ex) {
                tvEtapa.setText(Idioma.t("No pude preparar el parche en español: ", "Could not prepare the Spanish patch: ") + ex.getMessage());
                return;
            }
            ue.add(Uri.fromFile(es).toString());
            ne.add("Español");
        }
        i.putExtra(PatchService.EXTRA_EXTRAS, ue.toArray(new String[0]));
        i.putExtra(PatchService.EXTRA_EXTRAS_NOMBRES, ne.toArray(new String[0]));
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(i);
            } else {
                startService(i);
            }
        } catch (Exception e) {
            PatchState.ejecutando = false;
            PatchState.resultado = Idioma.t("No pude iniciar el servicio de parcheo: ", "Could not start the patch service: ") + e.getMessage();
        }
        actualizarPasosIso();
    }

    /** Pide a Android que conserve el permiso sobre un archivo elegido (el servicio lo usara despues). */
    private void recordar(Uri u) {
        if (u == null) {
            return;
        }
        try {
            getContentResolver().takePersistableUriPermission(u,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (Exception e) {
            try {
                getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception e2) {
                // el permiso temporal de esta sesion basta mientras la app siga viva
            }
        }
    }

    private void guardarSelecciones() {
        prefs.edit()
                .putString("iso", isoUri == null ? null : isoUri.toString())
                .putString("isoNombre", isoNombre)
                .putString("salida", salidaUri == null ? null : salidaUri.toString())
                .apply();
    }

    private void cargarSelecciones() {
        String a = prefs.getString("iso", null);
        String c = prefs.getString("salida", null);
        isoUri = a == null ? null : Uri.parse(a);
        salidaUri = c == null ? null : Uri.parse(c);
        isoNombre = prefs.getString("isoNombre", null);
    }

    // ------------------------------------------------------------------
    // Carpeta de PPSSPP
    // ------------------------------------------------------------------
    private DocumentFile resolverFucdat() {
        psp = null;
        String s = prefs.getString("tree", null);
        if (s == null) {
            errorCarpeta = Idioma.t("Aún no has elegido ninguna carpeta.", "You have not picked a folder yet.");
            return null;
        }
        DocumentFile raiz = DocumentFile.fromTreeUri(this, Uri.parse(s));
        if (raiz == null || !raiz.exists()) {
            errorCarpeta = Idioma.t("No puedo acceder a la carpeta elegida. Elígela de nuevo.", "I cannot access that folder. Pick it again.");
            return null;
        }
        DocumentFile dir = raiz;
        String nombre = raiz.getName();
        if (nombre == null || !nombre.equalsIgnoreCase("PSP")) {
            dir = raiz.findFile("PSP");
            if (dir == null) {
                errorCarpeta = Idioma.t("No encuentro la carpeta PSP ahí. Elige la carpeta PSP de PPSSPP.", "No PSP folder there. Pick the PPSSPP PSP folder.");
                return null;
            }
        }
        DocumentFile savedata = dir.findFile("SAVEDATA");
        if (savedata == null) {
            errorCarpeta = Idioma.t("Esa carpeta PSP no tiene SAVEDATA. ¿Es la de PPSSPP?", "That PSP folder has no SAVEDATA. Is it the PPSSPP one?");
            return null;
        }
        psp = dir;
        DocumentFile f = savedata.findFile("FUCDAT");
        if (f == null) {
            errorCarpeta = Idioma.t("Todavía no existe FUCDAT. Abre FUComplete en PPSSPP una vez ", "FUCDAT does not exist yet. Open FUComplete in PPSSPP once ")
                    + Idioma.t("para que el juego la cree y vuelve aquí.", "so the game creates it, then come back.");
            return null;
        }
        return f;
    }

    private void refrescarDesdeCarpeta() {
        fucdat = resolverFucdat();
        boolean ok = fucdat != null;
        habilitar(btnGuardar, ok);
        habilitar(btnAnadir, ok);
        tvBloqueo.setText(psp == null ? errorCarpeta : "");
        refrescarPlugins();
        refrescarMods();
        mostrarPestana(prefs.getInt("pestana", 0));
        if (!ok) {
            tvCarpeta.setText(errorCarpeta);
            actualizarBotonesOpciones();
            return;
        }
        tvCarpeta.setText(Idioma.t("Carpeta lista: PSP", "Folder ready: PSP"));
        DocumentFile cf = fucdat.findFile("CONFIG.BIN");
        if (cf != null) {
            byte[] b = leerTodo(cf.getUri(), 4096);
            if (b != null && b.length >= 0x1C) {
                config = b;
                tvAjustes.setText(Idioma.t("Ajustes cargados desde CONFIG.BIN.", "Settings loaded from CONFIG.BIN."));
            }
        } else {
            tvAjustes.setText(Idioma.t("No hay CONFIG.BIN todavía: se muestran los ajustes por defecto.", "No CONFIG.BIN yet: showing default settings."));
        }
        actualizarBotonesOpciones();
    }

    // ------------------------------------------------------------------
    // Ajustes (CONFIG.BIN)
    // ------------------------------------------------------------------
    private void cargarConfigPorDefecto() {
        try (InputStream in = getAssets().open("CONFIG.BIN")) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                bo.write(buf, 0, n);
            }
            if (bo.size() >= 0x1C) {
                config = bo.toByteArray();
            }
        } catch (IOException e) {
            // se queda el CONFIG vacío de 64 bytes
        }
    }

    private int indiceActual(Opciones.Opcion o) {
        for (int k = 0; k < o.datos.length; k++) {
            byte[] d = o.datos[k];
            if (config.length < o.offset + d.length) {
                continue;
            }
            boolean igual = true;
            for (int j = 0; j < d.length; j++) {
                if (config[o.offset + j] != d[j]) {
                    igual = false;
                    break;
                }
            }
            if (igual) {
                return k;
            }
        }
        return -1;
    }

    private void actualizarBotonesOpciones() {
        for (int i = 0; i < opciones.length; i++) {
            Opciones.Opcion o = opciones[i];
            int k = indiceActual(o);
            btnOpcion[i].setText(k >= 0 ? o.etiquetas[k] : Idioma.t("Personalizado", "Custom"));
        }
    }

    private void elegirValor(final int idx) {
        final Opciones.Opcion o = opciones[idx];
        dialogo()
                .setTitle(o.titulo)
                .setSingleChoiceItems(o.etiquetas, indiceActual(o), (d, which) -> {
                    System.arraycopy(o.datos[which], 0, config, o.offset, o.datos[which].length);
                    d.dismiss();
                    actualizarBotonesOpciones();
                    tvAjustes.setText(Idioma.t("Cambios sin guardar. Toca GUARDAR AJUSTES.", "Unsaved changes. Tap SAVE UPGRADES."));
                })
                .setNegativeButton(Idioma.t("Cancelar", "Cancel"), null)
                .show();
    }

    private void guardarAjustes() {
        if (fucdat == null) {
            return;
        }
        if (escribir(fucdat, "CONFIG.BIN", config)) {
            tvAjustes.setText(Idioma.t("Ajustes guardados en CONFIG.BIN.", "Saved to CONFIG.BIN."));
            avisoReinicio(Idioma.t("Mejoras guardadas.", "Upgrades saved."));
        } else {
            tvAjustes.setText(Idioma.t("No se pudo guardar CONFIG.BIN.", "Could not save CONFIG.BIN."));
        }
    }

    // ------------------------------------------------------------------
    // Mods (NATIVEPSP)
    // ------------------------------------------------------------------
    private void cargarListaDeArchivos() {
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(getAssets().open("filelist.csv"), "UTF-8"))) {
            String linea;
            while ((linea = r.readLine()) != null) {
                int c = linea.indexOf(',');
                if (c <= 0) {
                    continue;
                }
                String id = linea.substring(0, c).trim();
                String ruta = linea.substring(c + 1).trim();
                String nom = ruta.substring(ruta.lastIndexOf('/') + 1);
                if (!nombreAId.containsKey(nom)) {
                    nombreAId.put(nom, id);
                }
                String min = nom.toLowerCase(Locale.ROOT);
                if (!minusculaAId.containsKey(min)) {
                    minusculaAId.put(min, id);
                }
                idARuta.put(id, ruta);
            }
        } catch (IOException e) {
            // sin lista no se podrán reconocer archivos
        }
    }

    private void instalarMods(final List<Uri> uris) {
        if (fucdat == null || uris.isEmpty()) {
            return;
        }
        tvMods.setText(Idioma.t("Copiando mods...", "Copying mods..."));
        new Thread(() -> {
            int ok = 0;
            List<String> noReconocidos = new ArrayList<>();
            List<String> fallos = new ArrayList<>();

            DocumentFile nat = fucdat.findFile("NATIVEPSP");
            if (nat == null) {
                nat = fucdat.createDirectory("NATIVEPSP");
            }
            if (nat == null) {
                decir(tvMods, Idioma.t("No pude abrir la carpeta NATIVEPSP.", "Could not open the NATIVEPSP folder."));
                return;
            }
            byte[] tabla = leerTabla(nat);

            // los .zip se abren aquí: sus archivos entran en la lista y los plugins van a PSP/PLUGINS
            List<Uri> origenes = new ArrayList<>();
            List<String> nombres = new ArrayList<>();
            List<Long> tamanos = new ArrayList<>();
            List<File> temporales = new ArrayList<>();
            java.util.Set<String> puestos = new java.util.LinkedHashSet<>();
            java.util.Set<String> malos = new java.util.LinkedHashSet<>();
            for (Uri u : uris) {
                String nombre = nombreDe(u);
                if (nombre == null || !nombre.toLowerCase(Locale.ROOT).endsWith(".zip")) {
                    origenes.add(u);
                    nombres.add(nombre);
                    tamanos.add(tamanoDe(u));
                    continue;
                }
                decir(tvMods, Idioma.t("Abriendo ", "Opening ") + nombre + " ...");
                try {
                    for (ZipMods.Archivo a : ZipMods.abrir(() -> getContentResolver().openInputStream(u), nombre, getCacheDir())) {
                        temporales.add(a.temporal);
                        if (a.plugin != null) {
                            if (copiarPlugin(a)) {
                                puestos.add(a.plugin);
                            } else {
                                malos.add(a.plugin);
                            }
                            continue;
                        }
                        String min = a.ruta.toLowerCase(Locale.ROOT);
                        // del zip solo se toman .pac y nombres del juego; los léeme e imágenes se ignoran
                        if (min.endsWith(".pac") || minusculaAId.containsKey(min)) {
                            origenes.add(Uri.fromFile(a.temporal));
                            nombres.add(a.ruta);
                            tamanos.add(a.temporal.length());
                        }
                    }
                } catch (Exception e) {
                    fallos.add(nombre);
                }
            }

            for (int i = 0; i < origenes.size(); i++) {
                String nombre = nombres.get(i);
                String id = null;
                if (nombre != null) {
                    id = nombreAId.get(nombre);
                    if (id == null) {
                        id = minusculaAId.get(nombre.toLowerCase(Locale.ROOT));
                    }
                }
                if (id == null) {
                    noReconocidos.add(nombre == null ? "?" : nombre);
                    continue;
                }
                decir(tvMods, Idioma.t("Copiando ", "Copying ") + nombre + " ...");
                try {
                    if (copiarConCabecera(origenes.get(i), nat, id, tamanos.get(i))) {
                        int n = Integer.parseInt(id);
                        if (n >= 0 && n < TAM_FILE_BIN * 8) {
                            tabla[n / 8] |= (byte) (1 << (n % 8));
                        }
                        ok++;
                    } else {
                        fallos.add(nombre);
                    }
                } catch (Exception e) {
                    fallos.add(nombre);
                }
            }
            for (File t : temporales) {
                t.delete();
            }

            boolean tablaOk = escribir(nat, "FILE.BIN", tabla);

            boolean activado = false;
            if (ok > 0 && config.length > 0x10 && config[0x10] != 1) {
                config[0x10] = 1;
                activado = escribir(fucdat, "CONFIG.BIN", config);
            }

            StringBuilder sb = new StringBuilder();
            sb.append(Idioma.t("Instalados: ", "Installed: ")).append(ok).append(Idioma.t(" archivo(s).", " file(s)."));
            if (!tablaOk) {
                sb.append(Idioma.t("\nNo se pudo actualizar FILE.BIN.", "\nCould not update FILE.BIN."));
            }
            if (activado) {
                sb.append(Idioma.t("\nFile Replacer activado.", "\nFile Replacer enabled."));
            }
            puestos.removeAll(malos);
            if (!puestos.isEmpty()) {
                sb.append(Idioma.t("\nPlugins instalados: ", "\nPlugins installed: ")).append(TextUtils.join(", ", puestos));
                sb.append(Idioma.t("\nEn PPSSPP activa Ajustes > Sistema > Activar plugins y reinicia el juego.",
                        "\nIn PPSSPP turn on Settings > System > Enable plugins and restart the game."));
            }
            if (!malos.isEmpty()) {
                sb.append(Idioma.t("\nPlugins con error: ", "\nPlugins with errors: ")).append(TextUtils.join(", ", malos));
            }
            if (!noReconocidos.isEmpty()) {
                sb.append(Idioma.t("\nNo reconocidos (el nombre debe ser el original del juego): ", "\nNot recognized (use the original game name): "));
                sb.append(TextUtils.join(", ", noReconocidos));
            }
            if (!fallos.isEmpty()) {
                sb.append(Idioma.t("\nFallaron: ", "\nFailed: ")).append(TextUtils.join(", ", fallos));
            }
            final String msg = sb.toString();
            final boolean cambio = ok > 0 || !puestos.isEmpty();
            runOnUiThread(() -> {
                tvMods.setText(msg);
                actualizarBotonesOpciones();
                refrescarMods();
                refrescarPlugins();
                if (cambio) avisoReinicio(Idioma.t("Mods instalados.", "Mods installed."));
            });
        }).start();
    }

    /** Copia un archivo de un plugin a PSP/PLUGINS/<plugin>/, creando las carpetas que falten. */
    private boolean copiarPlugin(ZipMods.Archivo a) {
        String[] partes = ("PLUGINS/" + a.plugin + "/" + a.ruta).split("/");
        DocumentFile dir = psp;
        for (int i = 0; i < partes.length - 1 && dir != null; i++) {
            DocumentFile hijo = dir.findFile(partes[i]);
            dir = hijo != null ? hijo : dir.createDirectory(partes[i]);
        }
        byte[] datos = leerTodo(Uri.fromFile(a.temporal), Integer.MAX_VALUE);
        return dir != null && datos != null && escribir(dir, partes[partes.length - 1], datos);
    }

    private byte[] leerTabla(DocumentFile nat) {
        byte[] tabla = new byte[TAM_FILE_BIN];
        DocumentFile ft = nat.findFile("FILE.BIN");
        if (ft != null) {
            byte[] existente = leerTodo(ft.getUri(), 4096);
            if (existente != null) {
                System.arraycopy(existente, 0, tabla, 0, Math.min(existente.length, TAM_FILE_BIN));
            }
        }
        return tabla;
    }

    /** Copia el archivo a NATIVEPSP/<id> con los 4 bytes de tamaño (little endian) delante. */
    private boolean copiarConCabecera(Uri origen, DocumentFile nat, String id, long tam) throws IOException {
        DocumentFile dest = nat.findFile(id);
        if (dest == null) {
            dest = nat.createFile("application/octet-stream", id);
        }
        if (dest == null) {
            return false;
        }
        try (InputStream in = getContentResolver().openInputStream(origen);
             OutputStream out = getContentResolver().openOutputStream(dest.getUri(), "wt")) {
            if (in == null || out == null) {
                return false;
            }
            byte[] buf = new byte[1 << 16];
            int n;
            if (tam >= 0) {
                out.write(cabecera(tam));
                long total = 0;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    total += n;
                }
                if (total != tam) {
                    out.flush();
                    dest.delete();
                    return false;
                }
            } else {
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                while ((n = in.read(buf)) > 0) {
                    bo.write(buf, 0, n);
                }
                out.write(cabecera(bo.size()));
                out.write(bo.toByteArray());
            }
        }
        return true;
    }

    private byte[] cabecera(long tam) {
        return new byte[]{
                (byte) (tam & 0xFF),
                (byte) ((tam >> 8) & 0xFF),
                (byte) ((tam >> 16) & 0xFF),
                (byte) ((tam >> 24) & 0xFF)};
    }

    /** Lista de mods: desactivar solo apaga su bit en FILE.BIN; el archivo se conserva. */
    private void refrescarMods() {
        listaMods.removeAllViews();
        if (fucdat == null) {
            return;
        }
        DocumentFile nat = fucdat.findFile("NATIVEPSP");
        if (nat == null) {
            return;
        }
        byte[] tabla = leerTabla(nat);
        for (DocumentFile f : nat.listFiles()) {
            final String n = f.getName();
            if (n == null || !n.matches("\\d{4}") || esProtegido(n)) {
                continue;
            }
            int idx = Integer.parseInt(n);
            if (idx >= TAM_FILE_BIN * 8) {
                continue;
            }
            final boolean activo = (tabla[idx / 8] & (1 << (idx % 8))) != 0;
            String ruta = idARuta.get(n);
            final String nombre = ruta == null ? n : ruta.substring(ruta.lastIndexOf('/') + 1);
            LinearLayout fila = fila();
            fila.setGravity(Gravity.CENTER_VERTICAL);
            fila.addView(texto(nombre + "\n" + tamanoLegible(f.length()) + " · "
                    + (activo ? Idioma.t("Activo", "Enabled") : Idioma.t("Desactivado", "Disabled")),
                    13, activo ? cTexto : cSub, false), peso());
            Button b = chico(activo ? Idioma.t("Desactivar", "Disable") : Idioma.t("Activar", "Enable"));
            b.setOnClickListener(v -> cambiarMod(nat, idx, !activo, null));
            fila.addView(b);
            Button basura = chico("\uD83D\uDDD1");
            basura.setContentDescription(Idioma.t("Borrar", "Delete"));
            basura.setOnClickListener(v -> dialogo()
                    .setTitle(Idioma.t("¿Borrar mod?", "Delete mod?"))
                    .setMessage(nombre)
                    .setPositiveButton(Idioma.t("Borrar", "Delete"), (d, w) -> cambiarMod(nat, idx, false, f))
                    .setNegativeButton(Idioma.t("Cancelar", "Cancel"), null)
                    .show());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(52), ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = dp(6);
            fila.addView(basura, lp);
            add(listaMods, fila, 10);
        }
    }

    private void cambiarMod(DocumentFile nat, int idx, boolean activo, DocumentFile borrar) {
        if (borrar != null && !borrar.delete()) {
            tvMods.setText(Idioma.t("No se pudo borrar.", "Could not delete."));
            return;
        }
        byte[] tabla = leerTabla(nat);
        if (activo) {
            tabla[idx / 8] |= (byte) (1 << (idx % 8));
        } else {
            tabla[idx / 8] &= (byte) ~(1 << (idx % 8));
        }
        if (!escribir(nat, "FILE.BIN", tabla)) {
            tvMods.setText(Idioma.t("No se pudo actualizar FILE.BIN.", "Could not update FILE.BIN."));
        } else {
            avisoReinicio(Idioma.t("Mods actualizados.", "Mods updated."));
        }
        refrescarMods();
    }

    // ------------------------------------------------------------------
    // Plugins (PSP/PLUGINS)
    // ------------------------------------------------------------------
    private void refrescarPlugins() {
        listaPlugins.removeAllViews();
        if (psp == null) {
            return;
        }
        plugin("EffectTimers", "effect_timers.prx", Idioma.t("Tiempo de efectos", "Effect timers"),
                Idioma.t("Muestra cuánto les queda a tus bebidas, melodías y demás efectos.", "Shows how long your drinks, songs and other effects last."));
        plugin("SharpnessIndicator", "sharpness_indicator.prx", Idioma.t("Indicador de filo", "Sharpness indicator"),
                Idioma.t("Muestra el filo de tu arma para saber cuándo afilar.", "Shows your weapon sharpness so you know when to whet."));
        plugin("PartBreakerNotifier", "part_breaker_notifier.prx", Idioma.t("Aviso de partes rotas", "Part break notifier"),
                Idioma.t("Te avisa en pantalla cuando rompes una parte o cortas la cola.", "Tells you on screen when you break a part or cut the tail."));
        otrosPlugins();
    }

    /** Muestra las demás carpetas de PSP/PLUGINS cuyo plugin.ini las activa para la versión japonesa. */
    private void otrosPlugins() {
        DocumentFile plugins = psp.findFile("PLUGINS");
        if (plugins == null) {
            return;
        }
        for (DocumentFile dir : plugins.listFiles()) {
            String carpeta = dir.getName();
            if (!dir.isDirectory() || carpeta == null || carpeta.equals("EffectTimers")
                    || carpeta.equals("SharpnessIndicator") || carpeta.equals("PartBreakerNotifier")
                    || !esParaJapones(dir)) {
                continue;
            }
            add(listaPlugins, texto(carpeta + "  \u2713", 15, cTexto, true), 16);
            Button q = chico(Idioma.t("Quitar", "Remove"));
            q.setOnClickListener(v -> dialogo()
                    .setTitle(Idioma.t("¿Quitar ", "Remove ") + carpeta + "?")
                    .setPositiveButton(Idioma.t("Quitar", "Remove"), (d, w) -> {
                        if (!dir.delete()) {
                            Toast.makeText(this, Idioma.t("No se pudo quitar.", "Could not remove."), Toast.LENGTH_LONG).show();
                        } else {
                            avisoReinicio(Idioma.t("Plugin quitado.", "Plugin removed."));
                        }
                        refrescarPlugins();
                    })
                    .setNegativeButton(Idioma.t("Cancelar", "Cancel"), null)
                    .show());
            add(listaPlugins, q, 6);
        }
    }

    private boolean esParaJapones(DocumentFile dir) {
        for (DocumentFile f : dir.listFiles()) {
            if ("plugin.ini".equalsIgnoreCase(f.getName())) {
                byte[] datos = leerTodo(f.getUri(), 65536);
                return datos != null && PluginIni.esParaJapones(new String(datos, java.nio.charset.StandardCharsets.UTF_8));
            }
        }
        return false;
    }

    private void plugin(String carpeta, String prx, String titulo, String desc) {
        DocumentFile plugins = psp.findFile("PLUGINS");
        boolean puesto = plugins != null && plugins.findFile(carpeta) != null;
        add(listaPlugins, texto(titulo + (puesto ? "  \u2713" : ""), 15, cTexto, true), 16);
        add(listaPlugins, texto(desc, 12, cSub, false), 2);
        LinearLayout fila = fila();
        if (carpeta.equals("PartBreakerNotifier")) {
            Button en = chico(Idioma.t("Poner en inglés", "Install English"));
            en.setOnClickListener(v -> instalarPlugin(carpeta, prx, false));
            fila.addView(en, peso());
            Button es = chico(Idioma.t("Poner en español", "Install Spanish"));
            es.setOnClickListener(v -> instalarPlugin(carpeta, prx, true));
            LinearLayout.LayoutParams lp = peso();
            lp.leftMargin = dp(6);
            fila.addView(es, lp);
        } else {
            Button b = chico(puesto ? Idioma.t("Reinstalar", "Reinstall") : Idioma.t("Instalar", "Install"));
            b.setOnClickListener(v -> instalarPlugin(carpeta, prx, false));
            fila.addView(b, peso());
        }
        if (puesto) {
            Button q = chico("\uD83D\uDDD1");
            q.setContentDescription(Idioma.t("Quitar", "Remove"));
            q.setOnClickListener(v -> {
                DocumentFile d = plugins.findFile(carpeta);
                if (d != null && !d.delete()) {
                    Toast.makeText(this, Idioma.t("No se pudo quitar.", "Could not remove."), Toast.LENGTH_LONG).show();
                } else {
                    avisoReinicio(Idioma.t("Plugin quitado.", "Plugin removed."));
                }
                refrescarPlugins();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(52), ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = dp(6);
            fila.addView(q, lp);
        }
        add(listaPlugins, fila, 6);
    }

    private void instalarPlugin(String carpeta, String prx, boolean espanol) {
        boolean ok = false;
        try {
            DocumentFile plugins = psp.findFile("PLUGINS");
            if (plugins == null) {
                plugins = psp.createDirectory("PLUGINS");
            }
            DocumentFile dir = plugins.findFile(carpeta);
            if (dir == null) {
                dir = plugins.createDirectory(carpeta);
            }
            String origen = espanol ? prx.replace(".prx", "_es.prx") : prx;
            byte[] codigo = asset("plugins/" + carpeta + "/" + origen);
            byte[] ini = asset("plugins/" + carpeta + "/plugin.ini");
            if (espanol) {
                // el plugin lee su segundo idioma con "POR": en la copia en español esos textos están traducidos
                ini = new String(ini, "UTF-8").replace("Language = ENG", "Language = POR").getBytes("UTF-8");
            }
            ok = escribir(dir, prx, codigo) && escribir(dir, "plugin.ini", ini);
        } catch (Exception e) {
            ok = false;
        }
        if (ok) {
            avisoReinicio(Idioma.t("Plugin instalado.", "Plugin installed."));
        } else {
            Toast.makeText(this, Idioma.t("No se pudo instalar.", "Could not install."), Toast.LENGTH_LONG).show();
        }
        refrescarPlugins();
    }

    // ------------------------------------------------------------------
    // Texturas (PSP/TEXTURES)
    // ------------------------------------------------------------------
    private DocumentFile buscar(DocumentFile dir, String nombre) {
        for (DocumentFile f : dir.listFiles()) {
            if (nombre.equalsIgnoreCase(f.getName())) return f;
        }
        return null;
    }

    private DocumentFile carpetaEn(DocumentFile dir, String nombre) throws IOException {
        DocumentFile d = buscar(dir, nombre);
        if (d == null) d = dir.createDirectory(nombre);
        if (d == null || !d.isDirectory()) throw new IOException(nombre);
        return d;
    }

    private void instalarIconos(final Button boton) {
        if (psp == null) return;
        habilitar(boton, false);
        new Thread(() -> {
            String error = null;
            try {
                DocumentFile juego = carpetaEn(carpetaEn(psp, "TEXTURES"), "ULJM05500");
                if (buscar(juego, "textures.zip") != null) {
                    throw new IOException(Idioma.t("Tus texturas están en textures.zip. Descomprímelo en la misma carpeta y vuelve a intentar.",
                            "Your textures are in textures.zip. Unzip it in the same folder and try again."));
                }
                DocumentFile ini = buscar(juego, "textures.ini");
                String antes = null;
                if (ini != null) {
                    byte[] b = leerTodo(ini.getUri(), 8 * 1024 * 1024);
                    if (b == null || b.length >= 8 * 1024 * 1024) {
                        throw new IOException(Idioma.t("No pude leer textures.ini.", "Could not read textures.ini."));
                    }
                    antes = new String(b, "UTF-8");
                }
                String nuevo = TexturasIni.fusionar(antes);
                if (nuevo == null) {
                    throw new IOException(Idioma.t("Tu paquete de texturas usa otro tipo de hash y estos iconos no funcionarían. No se cambió nada.",
                            "Your texture pack uses another hash type, so these icons would not work. Nothing was changed."));
                }
                DocumentFile iconos = carpetaEn(juego, TexturasIni.CARPETA);
                for (int i = 1; i <= 6; i++) {
                    if (!escribir(iconos, "0" + i + ".png", asset("iconos_mapa/0" + i + ".png"))) {
                        throw new IOException("0" + i + ".png");
                    }
                }
                if (!nuevo.equals(antes)) {
                    // copia del original, una sola vez
                    if (antes != null && buscar(juego, "textures.ini.bak") == null
                            && !escribir(juego, "textures.ini.bak", antes.getBytes("UTF-8"))) {
                        throw new IOException("textures.ini.bak");
                    }
                    String nombre = ini == null ? "textures.ini" : ini.getName();
                    if (!escribir(juego, nombre, nuevo.getBytes("UTF-8"))) throw new IOException(nombre);
                }
            } catch (Exception e) {
                error = e.getMessage();
            }
            final String fallo = error;
            runOnUiThread(() -> {
                habilitar(boton, true);
                if (fallo == null) {
                    avisoReinicio(Idioma.t("Iconos instalados. Activa Reemplazar texturas en PPSSPP.", "Icons installed. Turn on Replace textures in PPSSPP."));
                } else {
                    dialogo().setTitle(Idioma.t("No se pudo instalar", "Could not install")).setMessage(fallo)
                            .setPositiveButton("OK", null).show();
                }
            });
        }).start();
    }

    /** Borra solo lo que instaló esta app: sus líneas, sus 6 PNG y su carpeta si queda vacía. */
    private void quitarIconos(final Button boton) {
        if (psp == null) return;
        habilitar(boton, false);
        new Thread(() -> {
            String error = null;
            boolean habia = false;
            try {
                DocumentFile dir = buscar(psp, "TEXTURES");
                DocumentFile juego = dir == null ? null : buscar(dir, "ULJM05500");
                if (juego != null) {
                    DocumentFile ini = buscar(juego, "textures.ini");
                    if (ini != null) {
                        byte[] b = leerTodo(ini.getUri(), 8 * 1024 * 1024);
                        if (b == null || b.length >= 8 * 1024 * 1024) {
                            throw new IOException(Idioma.t("No pude leer textures.ini.", "Could not read textures.ini."));
                        }
                        String antes = new String(b, "UTF-8");
                        String nuevo = TexturasIni.quitar(antes);
                        if (!nuevo.equals(antes)) {
                            habia = true;
                            if (!escribir(juego, ini.getName(), nuevo.getBytes("UTF-8"))) throw new IOException(ini.getName());
                        }
                    }
                    DocumentFile iconos = buscar(juego, TexturasIni.CARPETA);
                    if (iconos != null) {
                        habia = true;
                        for (int i = 1; i <= 6; i++) {
                            DocumentFile png = buscar(iconos, "0" + i + ".png");
                            if (png != null && !png.delete()) throw new IOException(png.getName());
                        }
                        if (iconos.listFiles().length == 0) iconos.delete();
                    }
                }
            } catch (Exception e) {
                error = e.getMessage();
            }
            final String fallo = error;
            final boolean quitado = habia;
            runOnUiThread(() -> {
                habilitar(boton, true);
                if (fallo != null) {
                    dialogo().setTitle(Idioma.t("No se pudo quitar", "Could not remove")).setMessage(fallo)
                            .setPositiveButton("OK", null).show();
                } else if (quitado) {
                    avisoReinicio(Idioma.t("Iconos quitados.", "Icons removed."));
                } else {
                    Toast.makeText(this, Idioma.t("No estaban instalados.", "They were not installed."), Toast.LENGTH_LONG).show();
                }
            });
        }).start();
    }

    /** Android deja PPSSPP vivo en memoria: hay que forzar su detención para que lea los cambios. */
    private void avisoReinicio(String hecho) {
        if (isDestroyed() || isFinishing()) return;
        final List<String> instalados = new ArrayList<>();
        for (String p : new String[]{"org.ppsspp.ppsspp", "org.ppsspp.ppssppgold"}) {
            if (getPackageManager().getLaunchIntentForPackage(p) != null) instalados.add(p);
        }
        AlertDialog.Builder d = dialogo()
                .setTitle(Idioma.t("Fuerza la detención de PPSSPP", "Force stop PPSSPP"))
                .setMessage(hecho + "\n\n" + Idioma.t("Para que el cambio se aplique, abre la información de PPSSPP, toca Forzar detención y vuelve a abrir el juego.",
                        "To apply the change, open PPSSPP app info, tap Force stop and start the game again."))
                .setNegativeButton(Idioma.t("Cerrar", "Close"), null);
        if (instalados.size() == 1) {
            d.setPositiveButton(Idioma.t("Abrir información", "Open app info"), (a, w) -> infoApp(instalados.get(0)));
        } else if (instalados.size() == 2) {
            d.setPositiveButton("PPSSPP", (a, w) -> infoApp(instalados.get(0)));
            d.setNeutralButton("PPSSPP Gold", (a, w) -> infoApp(instalados.get(1)));
        }
        d.show();
    }

    private void infoApp(String paquete) {
        try {
            startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + paquete)));
        } catch (Exception e) {
            Toast.makeText(this, Idioma.t("No pude abrirla.", "Could not open it."), Toast.LENGTH_LONG).show();
        }
    }

    private byte[] asset(String ruta) throws IOException {
        try (InputStream in = getAssets().open(ruta)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                bo.write(buf, 0, n);
            }
            return bo.toByteArray();
        }
    }

    private boolean esProtegido(String id) {
        for (String p : PROTEGIDOS) {
            if (p.equals(id)) {
                return true;
            }
        }
        return false;
    }

    private String tamanoLegible(long b) {
        if (b >= 1024 * 1024) {
            return String.format(Locale.ROOT, "%.1f MB", b / 1048576.0);
        }
        return Math.max(1, b / 1024) + " KB";
    }

    // ------------------------------------------------------------------
    // PPSSPP
    // ------------------------------------------------------------------
    private void abrirPpsspp() {
        String[] paquetes = {"org.ppsspp.ppsspp", "org.ppsspp.ppssppgold"};
        for (String p : paquetes) {
            Intent i = getPackageManager().getLaunchIntentForPackage(p);
            if (i != null) {
                startActivity(i);
                return;
            }
        }
        Toast.makeText(this, Idioma.t("No encuentro PPSSPP instalado.", "PPSSPP is not installed."), Toast.LENGTH_LONG).show();
    }

    // ------------------------------------------------------------------
    // Utilidades de archivos
    // ------------------------------------------------------------------
    private byte[] leerTodo(Uri u, int max) {
        try (InputStream in = getContentResolver().openInputStream(u)) {
            if (in == null) {
                return null;
            }
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0 && bo.size() < max) {
                bo.write(buf, 0, n);
            }
            return bo.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    private boolean escribir(DocumentFile dir, String nombre, byte[] datos) {
        try {
            DocumentFile f = dir.findFile(nombre);
            if (f == null) {
                f = dir.createFile("application/octet-stream", nombre);
            }
            if (f == null) {
                return false;
            }
            try (OutputStream out = getContentResolver().openOutputStream(f.getUri(), "wt")) {
                if (out == null) {
                    return false;
                }
                out.write(datos);
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private String nombreDe(Uri u) {
        try (Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME},
                null, null, null)) {
            if (c != null && c.moveToFirst()) {
                return c.getString(0);
            }
        } catch (Exception e) {
            // sin nombre
        }
        return null;
    }

    private long tamanoDe(Uri u) {
        try (Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.SIZE},
                null, null, null)) {
            if (c != null && c.moveToFirst() && !c.isNull(0)) {
                return c.getLong(0);
            }
        } catch (Exception e) {
            // tamaño desconocido
        }
        return -1;
    }
}
