package com.fucomplete.android;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

import java.io.File;

/**
 * Servicio en primer plano que parchea la ISO. Muestra una notificacion con el paso actual
 * ("Paso 2 de 5") y el progreso, y mantiene el proceso vivo aunque salgas de la app.
 */
public class PatchService extends Service {

    static final String EXTRA_ISO = "iso";
    static final String EXTRA_PARCHE = "parche";
    static final String EXTRA_NOMBRE_PARCHE = "nombreParche";
    static final String EXTRA_SALIDA = "salida";
    static final String EXTRA_EXTRAS = "extras";
    static final String EXTRA_EXTRAS_NOMBRES = "extrasNombres";

    private static final int NOTIF_PROGRESO = 42;
    private static final int NOTIF_FINAL = 43;
    private static final String CANAL = "parcheo";

    private static boolean corriendo = false;

    private PowerManager.WakeLock wakeLock;
    private PendingIntent abrirApp;
    private long ultimaNotificacion = 0;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Idioma.cargar(this);
        crearCanal();
        Intent abrir = new Intent(this, MainActivity.class);
        abrir.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        abrirApp = PendingIntent.getActivity(this, 0, abrir,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        // Hay que llamar a startForeground enseguida, siempre.
        Notification n = construir("FUComplete", Idioma.t("Preparando...", "Preparing..."), 0, true);
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_PROGRESO, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } else {
            startForeground(NOTIF_PROGRESO, n);
        }

        if (intent == null || corriendo) {
            if (!corriendo) {
                PatchState.ejecutando = false;
                stopSelf();
            }
            return START_NOT_STICKY;
        }
        corriendo = true;

        final Uri iso = Uri.parse(intent.getStringExtra(EXTRA_ISO));
        final String textoParche = intent.getStringExtra(EXTRA_PARCHE);
        final Uri parche = textoParche == null ? null : Uri.parse(textoParche);
        final String nombreParche = intent.getStringExtra(EXTRA_NOMBRE_PARCHE);
        final Uri salida = Uri.parse(intent.getStringExtra(EXTRA_SALIDA));
        final java.util.List<Uri> extras = new java.util.ArrayList<>();
        final java.util.List<String> nombresExtras = new java.util.ArrayList<>();
        String[] ue = intent.getStringArrayExtra(EXTRA_EXTRAS);
        String[] ne = intent.getStringArrayExtra(EXTRA_EXTRAS_NOMBRES);
        if (ue != null) {
            for (int i = 0; i < ue.length; i++) {
                extras.add(Uri.parse(ue[i]));
                nombresExtras.add(ne != null && i < ne.length ? ne[i] : "extra");
            }
        }
        final File trabajo = carpetaTrabajo();

        PatchState.reiniciar();
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FUComplete:parcheo");
        wakeLock.acquire(3L * 60 * 60 * 1000);

        final IsoPatcher.Escucha escucha = new IsoPatcher.Escucha() {
            @Override
            public void paso(int n, int total, String texto) {
                PatchState.paso = n;
                PatchState.total = total;
                PatchState.etapa = texto;
                PatchState.progreso = 0;
                PatchState.hecho = 0;
                PatchState.totalBytes = 0;
                actualizarNotificacion(true);
            }

            @Override
            public void progreso(long hecho, long total) {
                if (total <= 0) {
                    return;
                }
                PatchState.hecho = hecho;
                PatchState.totalBytes = total;
                PatchState.progreso = (int) Math.min(1000, hecho * 1000 / total);
                actualizarNotificacion(false);
            }
        };

        new Thread(new Runnable() {
            @Override
            public void run() {
                String res;
                try {
                    res = IsoPatcher.parchear(PatchService.this, iso, parche, nombreParche, extras, nombresExtras, salida, trabajo, escucha);
                } catch (Throwable t) {
                    String m = t.getMessage();
                    res = "Error: " + (m == null ? t.getClass().getSimpleName() : m);
                }
                terminar(res);
            }
        }).start();
        return START_NOT_STICKY;
    }

    private File carpetaTrabajo() {
        File base = getExternalFilesDir(null);
        if (base == null) {
            base = getFilesDir();
        }
        return new File(base, "trabajo");
    }

    private void actualizarNotificacion(boolean forzar) {
        long ahora = System.currentTimeMillis();
        if (!forzar && ahora - ultimaNotificacion < 1000) {
            return;
        }
        ultimaNotificacion = ahora;
        String titulo = Idioma.t("Parcheando ISO - paso ", "Patching ISO - step ") + PatchState.paso + Idioma.t(" de ", " of ") + PatchState.total;
        String texto = PatchState.etapa + " - " + (PatchState.progreso / 10) + "%";
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.notify(NOTIF_PROGRESO, construir(titulo, texto, PatchState.progreso, true));
    }

    private void terminar(String res) {
        PatchState.resultado = res;
        PatchState.ejecutando = false;
        PatchState.terminado = true;
        corriendo = false;
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }
        boolean bien = res.startsWith(Idioma.t("Listo", "Done"));
        stopForeground(true);
        Notification.Builder b = nuevoBuilder();
        b.setSmallIcon(bien ? android.R.drawable.stat_sys_download_done : android.R.drawable.stat_notify_error)
                .setContentTitle(bien ? Idioma.t("Parcheo terminado", "Patching finished") : Idioma.t("El parcheo falló", "Patching failed"))
                .setContentText(res)
                .setStyle(new Notification.BigTextStyle().bigText(res))
                .setContentIntent(abrirApp)
                .setAutoCancel(true);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.notify(NOTIF_FINAL, b.build());
        stopSelf();
    }

    private Notification.Builder nuevoBuilder() {
        if (Build.VERSION.SDK_INT >= 26) {
            return new Notification.Builder(this, CANAL);
        }
        return new Notification.Builder(this);
    }

    private Notification construir(String titulo, String texto, int prog, boolean enCurso) {
        Notification.Builder b = nuevoBuilder();
        b.setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(titulo)
                .setContentText(texto)
                .setOngoing(enCurso)
                .setOnlyAlertOnce(true)
                .setContentIntent(abrirApp);
        if (enCurso) {
            b.setProgress(1000, prog, false);
        }
        if (Build.VERSION.SDK_INT < 26) {
            b.setPriority(Notification.PRIORITY_LOW);
        }
        if (Build.VERSION.SDK_INT >= 31) {
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }
        return b.build();
    }

    private void crearCanal() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel c = new NotificationChannel(CANAL, Idioma.t("Parcheo de ISO", "ISO patching"),
                    NotificationManager.IMPORTANCE_LOW);
            c.setDescription(Idioma.t("Progreso del parcheo de la ISO de FUComplete", "FUComplete ISO patching progress"));
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            nm.createNotificationChannel(c);
        }
    }

    @Override
    public void onDestroy() {
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }
        super.onDestroy();
    }
}
