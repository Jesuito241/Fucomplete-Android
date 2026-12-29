package com.fucomplete.android;

import android.content.Context;
import java.io.*;

/** Números de daño (mhfu_damage_numbers, de su autor original) para la ISO japonesa. */
final class DanoJp {
    static void aplicar(Context ctx, File iso) throws IOException {
        try (RandomAccessFile f = new RandomAccessFile(iso, "rw")) {
            long[] loc = IsoReader.buscar(f, "PSP_GAME/SYSDIR/EBOOT.BIN");
            if (loc == null) throw new IOException(Idioma.t("No encuentro EBOOT.BIN en la ISO.", "EBOOT.BIN not found in the ISO."));
            byte[] eb = new byte[(int) loc[1]];
            f.seek(loc[0]);
            f.readFully(eb);
            if (leer(eb, 0) != 0x464C457F) throw new IOException(Idioma.t("Números de daño: el EBOOT está cifrado.", "Upgrades: the EBOOT is encrypted."));
            copiar(ctx, eb, "dano/DAMAGE_NUMBERS_JP.bin", 0x0891D900);
            copiar(ctx, eb, "dano/DAMAGE_DRAWING_JP.bin", 0x0891DA80);
            copiar(ctx, eb, "dano/COPY_MATRIX.bin", 0x0891DDD0);
            // OJO: no usar k0/k1, el juego guarda ahi un puntero (causaba el crash)
            // copia el interruptor (CONFIG.BIN, posición 0x3F) antes de cada dibujo
            int[] puente = {0x3C1908A3, 0x9339588F, 0x3C180892, 0xA319D9C0, 0x0A2476A0, 0};
            for (int k = 0; k < puente.length; k++) cambiar(eb, 0x0891DE00 + 4 * k, 0, puente[k]);
            eb[pos(0x0891D9C0)] = 0; // apagado mientras no se active
            cambiar(eb, 0x08841DD0, 0x0E209BC9, 0x0A247780);
            cambiar(eb, 0x08869414, 0x03E00008, 0x0A247774);
            // vida del monstruo: se encadena al final del dibujo del daño (CONFIG.BIN, posición 0x3E)
            if (!Edicion.SIN_VIDA) {
                copiar(ctx, eb, "dano/HP_JP.bin", 0x0891DE20);
                cambiar(eb, 0x0891DD68, 0x0A210776, 0x0A247788); // j 0x08841DD8 -> j 0x0891DE20
            }
            // criticos en rojo: el color 5 pasa a ser 2 (rojo)
            cambiar(eb, 0x0891D9E0, 0x34010005, 0x34010002);
            // no dibujar numeros que quedan detras de la camara (salian reflejados en otra direccion)
            int[] filtro = {
                0x63BB3858,             // division de x (la que se quito abajo)
                0x4869003B,             // mfv t1, w
                0x1920FFC0, 0,          // blez t1: saltar este numero
                0x0A247708, 0           // volver a 0x0891DC20
            };
            for (int k = 0; k < filtro.length; k++) cambiar(eb, 0x0891DDD8 + 4 * k, 0, filtro[k]);
            cambiar(eb, 0x0891DC18, 0x63BB3858, 0x0A247776); // j 0x0891DDD8
            f.seek(loc[0]);
            f.write(eb);
        }
    }

    private static int pos(int dir) {
        return dir - 0x08801A4C;
    }

    private static int leer(byte[] b, int o) {
        return (b[o] & 255) | (b[o + 1] & 255) << 8 | (b[o + 2] & 255) << 16 | (b[o + 3] & 255) << 24;
    }

    private static void copiar(Context ctx, byte[] eb, String nombre, int dir) throws IOException {
        try (InputStream in = ctx.getAssets().open(nombre)) {
            int o = pos(dir);
            for (int x; (x = in.read()) >= 0; o++) {
                if (eb[o] != 0) throw new IOException(Idioma.t("Números de daño: la zona de memoria no está libre.", "Upgrades: the memory area is not free."));
                eb[o] = (byte) x;
            }
        }
    }

    private static void cambiar(byte[] eb, int dir, int antes, int despues) throws IOException {
        int o = pos(dir);
        if (leer(eb, o) != antes) throw new IOException(Idioma.t("Números de daño: ejecutable no reconocido.", "Upgrades: unknown executable."));
        for (int i = 0; i < 4; i++) eb[o + i] = (byte) (despues >>> (8 * i));
    }
}
