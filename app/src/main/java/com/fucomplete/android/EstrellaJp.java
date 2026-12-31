package com.fucomplete.android;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

/**
 * Estrella delante del nombre de las misiones clave (bit 26 del tipo de mision) para la ISO japonesa.
 * El dato de la mision clave sigue lo documentado por Whetstone (mhfu-blacksmith, vallode).
 */
final class EstrellaJp {

    private static final long EBOOT_DIR = 0x08801A4CL;
    private static final long LOBBY_DIR = 0x09A5A580L;
    private static final int LOBBY_INDICE = 50;

    /** Nombre en la tarjeta de la mision. */
    private static final int[] TARJETA = {
            0x27BDFFE0, 0xAFBF001C, 0xAFA40018, 0x0E6A1588, 0x00000000, 0xAFA20014,
            0x8FA40018, 0x0E6A0B9C, 0x00000000, 0x8C480000, 0x00084682, 0x31080001,
            0x8FA20014, 0x11000016, 0x00000000, 0x3C090892, 0x2529ED80, 0x340A00E2,
            0xA12A0000, 0x340A0098, 0xA12A0001, 0x340A0085, 0xA12A0002, 0x00405821,
            0x252C0003, 0x340D0096, 0x916E0000, 0xA18E0000, 0x256B0001, 0x258C0001,
            0x11C00004, 0x25ADFFFF, 0x15A0FFF9, 0x00000000, 0xA1800000, 0x01201021,
            0x8FBF001C, 0x03E00008, 0x27BD0020
    };

    /** Nombre en la segunda vista de mision. */
    private static final int[] VISTA = {
            0x27BDFFE0, 0xAFBF001C, 0xAFA40018, 0x0E6A2A88, 0x00000000, 0xAFA20014,
            0x8FA40018, 0x0E6A2A78, 0x00000000, 0x8C480000, 0x00084682, 0x31080001,
            0x8FA20014, 0x11000016, 0x00000000, 0x3C090892, 0x2529ED80, 0x340A00E2,
            0xA12A0000, 0x340A0098, 0xA12A0001, 0x340A0085, 0xA12A0002, 0x00405821,
            0x252C0003, 0x340D0096, 0x916E0000, 0xA18E0000, 0x256B0001, 0x258C0001,
            0x11C00004, 0x25ADFFFF, 0x15A0FFF9, 0x00000000, 0xA1800000, 0x01201021,
            0x8FBF001C, 0x03E00008, 0x27BD0020
    };

    static void aplicar(File iso) throws IOException {
        try (RandomAccessFile f = new RandomAccessFile(iso, "rw")) {
            long[] eboot = IsoReader.buscar(f, "PSP_GAME/SYSDIR/EBOOT.BIN");
            long[] data = IsoReader.buscar(f, "PSP_GAME/USRDIR/DATA.BIN");
            if (eboot == null || data == null) {
                throw new IOException("Faltan EBOOT.BIN o DATA.BIN");
            }
            // lobby_task.ovl (DATA.BIN ya descifrado)
            long lobby = data[0] + leer(f, data[0] + 4L * LOBBY_INDICE) * 2048L;
            if (leer(f, lobby) != 0x336F574DL) {
                throw new IOException("No encuentro lobby_task.ovl");
            }
            byte[] eb = new byte[(int) eboot[1]];
            f.seek(eboot[0]);
            f.readFully(eb);
            escribir(eb, 0x0891EC20L, TARJETA);
            escribir(eb, 0x0891ECD0L, VISTA);

            long uno = lobby + 0x09A87D60L - LOBBY_DIR;
            long dos = lobby + 0x09A8BA7CL - LOBBY_DIR;
            revisar(f, uno, 0x0E6A1588L, 0x0E247B08L);
            revisar(f, dos, 0x0E6A2A88L, 0x0E247B34L);

            f.seek(eboot[0]);
            f.write(eb);
            f.seek(uno);
            f.writeInt(Integer.reverseBytes(0x0E247B08));
            f.seek(dos);
            f.writeInt(Integer.reverseBytes(0x0E247B34));
        }
    }

    private static long leer(RandomAccessFile f, long pos) throws IOException {
        f.seek(pos);
        return Integer.reverseBytes(f.readInt()) & 0xFFFFFFFFL;
    }

    private static void revisar(RandomAccessFile f, long pos, long original, long nuevo) throws IOException {
        long w = leer(f, pos);
        if (w != original && w != nuevo) {
            throw new IOException("lobby_task.ovl no coincide: " + Long.toHexString(w));
        }
    }

    private static void escribir(byte[] eb, long dir, int[] codigo) throws IOException {
        int o = (int) (dir - EBOOT_DIR);
        for (int i = 0; i < codigo.length; i++) {
            for (int b = 0; b < 4; b++) {
                byte nuevo = (byte) (codigo[i] >>> (8 * b));
                int p = o + 4 * i + b;
                if (eb[p] != 0 && eb[p] != nuevo) {
                    throw new IOException("La zona del EBOOT para la estrella esta ocupada");
                }
                eb[p] = nuevo;
            }
        }
    }
}
