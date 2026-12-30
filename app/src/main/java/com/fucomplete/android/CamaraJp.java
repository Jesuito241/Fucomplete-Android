package com.fucomplete.android;

import android.content.Context;
import java.io.*;

/**
 * Cámara de objetivo (mhfu_target_camera, de su autor original) para la ISO japonesa.
 * Se instala siempre y arranca apagada: la enciende CONFIG.BIN, posición 0x3D.
 */
final class CamaraJp {
    static void aplicar(Context ctx, File iso) throws IOException {
        try (RandomAccessFile f = new RandomAccessFile(iso, "rw")) {
            long[] loc = IsoReader.buscar(f, "PSP_GAME/SYSDIR/EBOOT.BIN");
            if (loc == null) throw new IOException(Idioma.t("No encuentro EBOOT.BIN en la ISO.", "EBOOT.BIN not found in the ISO."));
            byte[] eb = new byte[(int) loc[1]];
            f.seek(loc[0]);
            f.readFully(eb);
            if (leer(eb, 0) != 0x464C457F) throw new IOException(Idioma.t("Cámara de objetivo: el EBOOT está cifrado.", "Target camera: the EBOOT is encrypted."));

            // variables que la cámara usa mientras se juega: nadie más debe ocuparlas
            libre(eb, 0x0891C620, 8);
            libre(eb, 0x0891C8F0, 0x24);

            copiar(ctx, eb, "cam/TARGET_CAM_JP.bin", 0x0891C920);
            copiar(ctx, eb, "cam/TARGET_CHANGE_JP.bin", 0x0891CAA0);
            copiar(ctx, eb, "cam/VERTEX.bin", 0x0891E2C0);
            copiar(ctx, eb, "cam/crosshair.bin", 0x0891E320);
            copiar(ctx, eb, "cam/SELECTOR_JP.bin", 0x0891E7C0); // salta huecos, muertos y otras zonas
            libre(eb, 0x0891E320 + 1044, 12); // el código copia 1056 bytes

            // puente del giro: si el interruptor está apagado, hace lo que hacía el juego
            escribir(eb, 0x0891E760, new int[]{
                    0x3C1908A3, 0x9339588D,     // t9 = CONFIG[0x3D]
                    0x13200003, 0,              // apagado -> saltar
                    0x0A247248, 0,              // j 0x0891C920
                    0x0A221C7F, 0x8E6401F4});   // j 0x088871FC ; lw a0,0x1F4(s3)
            // puente de botones e iconos
            escribir(eb, 0x0891E780, new int[]{
                    0x3C1908A3, 0x9339588D,
                    0x13200003, 0,
                    0x0A2472A8, 0,              // j 0x0891CAA0
                    0x0A21A503, 0xA464DD4A});   // j 0x0886940C ; sh a0,-0x22B6(v1)

            cambiar(eb, 0x088871F8, 0x8E6401F4, 0x0A2479D8); // j 0x0891E760
            cambiar(eb, 0x08869408, 0xA464DD4A, 0x0A2479E0); // j 0x0891E780
            sinChameleos(eb);
            f.seek(loc[0]);
            f.write(eb);
        }
    }

    /** Chameleos (tipo 59) no se puede fijar: ni con la cámara, ni al cambiar de objetivo, ni sale su icono. */
    private static void sinChameleos(byte[] eb) throws IOException {
        // cámara: se comporta como si no hubiera objetivo
        cambiar(eb, 0x0891C970, 0x01C04021, 0x91C801E8);
        cambiar(eb, 0x0891C974, 0x2508029A, 0x2508FFC5);
        cambiar(eb, 0x0891C978, 0x810B0000, 0x11000035);
        cambiar(eb, 0x0891C97C, 0x3C0C09A4, 0x81CB029A);
        cambiar(eb, 0x0891C980, 0x358C0C38, 0x3C0C09A4);
        cambiar(eb, 0x0891C984, 0x818D0000, 0x818D0C38);
        // selector: al buscar otro monstruo
        escribir(eb, 0x0891E8C0, new int[]{0x8109029A, 0x1539FFF8, 0x254AFFC5, 0x1140FFF6, 0x00000000, 0x0A247A27, 0x00000000});
        cambiar(eb, 0x0891E890, 0x8109029A, 0x0A247A30);
        cambiar(eb, 0x0891E894, 0x15390004, 0x910A01E8);
        // selector: el objetivo que ya estaba elegido
        escribir(eb, 0x0891E8E0, new int[]{0x2529FFC5, 0x1120FFDC, 0x00000000, 0x0A247A2D, 0x00000000});
        cambiar(eb, 0x0891E838, 0x0A247A2D, 0x0A247A38);
        cambiar(eb, 0x0891E83C, 0x00000000, 0x910901E8);
        // icono del objetivo
        escribir(eb, 0x0891E900, new int[]{0x2529FFC5, 0x1120FA34, 0x3C0800B4, 0x0A247373, 0x25080024});
        cambiar(eb, 0x0891CDC4, 0x3C0800B4, 0x0A247A40);
        cambiar(eb, 0x0891CDC8, 0x25080024, 0x91C901E8);
    }

    private static int pos(int dir) {
        return dir - 0x08801A4C;
    }

    private static int leer(byte[] b, int o) {
        return (b[o] & 255) | (b[o + 1] & 255) << 8 | (b[o + 2] & 255) << 16 | (b[o + 3] & 255) << 24;
    }

    private static void libre(byte[] eb, int dir, int largo) throws IOException {
        for (int o = pos(dir); o < pos(dir) + largo; o++) {
            if (eb[o] != 0) throw new IOException(Idioma.t("Cámara de objetivo: la zona de memoria no está libre.", "Target camera: the memory area is not free."));
        }
    }

    private static void copiar(Context ctx, byte[] eb, String nombre, int dir) throws IOException {
        try (InputStream in = ctx.getAssets().open(nombre)) {
            int o = pos(dir);
            for (int x; (x = in.read()) >= 0; o++) {
                if (eb[o] != 0) throw new IOException(Idioma.t("Cámara de objetivo: la zona de memoria no está libre.", "Target camera: the memory area is not free."));
                eb[o] = (byte) x;
            }
        }
    }

    private static void escribir(byte[] eb, int dir, int[] palabras) throws IOException {
        libre(eb, dir, 4 * palabras.length);
        for (int k = 0; k < palabras.length; k++) poner(eb, pos(dir) + 4 * k, palabras[k]);
    }

    private static void cambiar(byte[] eb, int dir, int antes, int despues) throws IOException {
        if (leer(eb, pos(dir)) != antes) throw new IOException(Idioma.t("Cámara de objetivo: ejecutable no reconocido.", "Target camera: unknown executable."));
        poner(eb, pos(dir), despues);
    }

    private static void poner(byte[] eb, int o, int v) {
        for (int i = 0; i < 4; i++) eb[o + i] = (byte) (v >>> (8 * i));
    }
}
