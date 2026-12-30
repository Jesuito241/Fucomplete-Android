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
            // HV: antes se escribia en la memoria de la mision en cada cuadro, aunque la opcion
            // estuviera apagada o la mision no estuviera cargada. Ahora pasa por GUARDA.
            cambiar(eb, 0x0891DAC4, 0x3C0809C4, 0x0E247788); // jal 0x0891DE20
            for (int dir = 0x0891DAC8; dir < 0x0891DB00; dir += 4) poner(eb, pos(dir), 0);
            escribir(eb, 0x0891DE20, GUARDA);
            // numeros de daño: que no se tapen entre si
            cambiar(eb, 0x0891DC74, 0x9109000F, 0x0A247828); // j SEPARAR
            cambiar(eb, 0x0891DC78, 0xAFA9000C, 0);
            escribir(eb, 0x0891E0A0, SEPARAR);
            escribir(eb, 0x0891E100, HUECOS);
            // El HP display por CWCheat escribe en 0x08841DD0. El juego ya no pasa por ahi:
            // se engancha antes (0x08841DC4) y se salta, asi el truco no tiene efecto.
            escribir(eb, 0x0891E120, DESVIO);
            cambiar(eb, 0x08841DC4, 0x0E22422A, 0x0A247848); // j DESVIO
            cambiar(eb, 0x08841DD0, 0x0E209BC9, 0);
            cambiar(eb, 0x08841DD4, 0x02802821, 0);
            cambiar(eb, 0x08869414, 0x03E00008, 0x0A247774);
            f.seek(loc[0]);
            f.write(eb);
        }
    }

    /** Solo escribe si los numeros estan activados y el codigo de la mision es el esperado. */
    private static final int[] GUARDA = {
            0x3C080892, 0x9109D9C0, 0x11200012, 0x3C0809AC, 0x8D092CA4, 0x3C0A0A24,
            0x354A7640, 0x112A0004, 0x3C0CA6A2, 0x358C02E4, 0x152C000A, 0x00000000,
            0xAD0A2CA4, 0x3C0809C4, 0x3C092403, 0x35290008, 0xAD09F7CC, 0x3C0809B6,
            0x3C090A24, 0x35297671, 0xAD093BFC, 0x03E00008, 0x00000000
    };

    /** Separa los numeros: cada uno de los 4 activos usa su propio hueco y sube un poco. */
    private static final int[] SEPARAR = {
            0x9109000F, 0xAFA9000C, 0x910A000E, 0x34090011, 0x012A5023, 0x000A5042,
            0x000C4882, 0x3C0D0892, 0x01A96821, 0x85A9E100, 0x85ADE102, 0x8FA10004,
            0x00000000, 0x00290821, 0xAFA10004, 0x8FA10008, 0x00000000, 0x002D0821,
            0x002A0823, 0xAFA10008, 0x0A24771F, 0x00000000
    };

    /** Desplazamiento (x, y) en pantalla de cada hueco. */
    private static final int[] HUECOS = {0x00000000, 0xFFF2001E, 0xFFF2FFE2, 0xFFE20000};

    /** jal 0x088908A8; nop; a0 = s5; j puente; a1 = s4 */
    private static final int[] DESVIO = {0x0E22422A, 0x00000000, 0x02A02021, 0x0A247780, 0x02802821};

    private static void escribir(byte[] eb, int dir, int[] palabras) throws IOException {
        for (int k = 0; k < palabras.length; k++) cambiar(eb, dir + 4 * k, 0, palabras[k]);
    }

    private static void poner(byte[] eb, int o, int v) {
        for (int i = 0; i < 4; i++) eb[o + i] = (byte) (v >>> (8 * i));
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
