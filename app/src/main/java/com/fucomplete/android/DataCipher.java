package com.fucomplete.android;

import java.io.IOException;
import java.io.RandomAccessFile;

/**
 * Descifrado de DATA.BIN de Monster Hunter Portable 2nd G (port a Java de mhef.psp.DataCipher).
 * Cifrado = sustitucion de bytes + XOR de palabras de 32 bits con una clave derivada del bloque.
 */
final class DataCipher {

    private static final byte[] DECODE = {
        (byte) 0xCB, (byte) 0x96, (byte) 0x85, (byte) 0xA6, (byte) 0x5F, (byte) 0x3E, (byte) 0xAB, (byte) 0x03, (byte) 0x50, (byte) 0xB7, (byte) 0x9C, (byte) 0x5C, (byte) 0xB2, (byte) 0x40, (byte) 0xEF, (byte) 0xF6,
        (byte) 0xFF, (byte) 0x61, (byte) 0x15, (byte) 0x29, (byte) 0xA2, (byte) 0xF1, (byte) 0xEC, (byte) 0x52, (byte) 0x35, (byte) 0x28, (byte) 0xD9, (byte) 0x68, (byte) 0x24, (byte) 0x36, (byte) 0xC4, (byte) 0x74,
        (byte) 0x26, (byte) 0xE2, (byte) 0xD5, (byte) 0x8C, (byte) 0x47, (byte) 0x4D, (byte) 0x2C, (byte) 0xFA, (byte) 0x86, (byte) 0x66, (byte) 0xC1, (byte) 0x4F, (byte) 0x0B, (byte) 0x81, (byte) 0x5B, (byte) 0x1B,
        (byte) 0xC0, (byte) 0x0A, (byte) 0xFD, (byte) 0x17, (byte) 0xA4, (byte) 0xA9, (byte) 0x6D, (byte) 0x63, (byte) 0xAD, (byte) 0xF3, (byte) 0xF4, (byte) 0x6E, (byte) 0x8D, (byte) 0x89, (byte) 0x14, (byte) 0xDD,
        (byte) 0x59, (byte) 0x87, (byte) 0x4A, (byte) 0x30, (byte) 0xCE, (byte) 0xFE, (byte) 0x3F, (byte) 0x7E, (byte) 0x06, (byte) 0x49, (byte) 0xA5, (byte) 0x04, (byte) 0x5E, (byte) 0xD0, (byte) 0xDE, (byte) 0xE8,
        (byte) 0x0F, (byte) 0xD4, (byte) 0x13, (byte) 0x1F, (byte) 0xBA, (byte) 0xB9, (byte) 0x69, (byte) 0x71, (byte) 0x3D, (byte) 0xE4, (byte) 0xDC, (byte) 0x58, (byte) 0x90, (byte) 0x34, (byte) 0x3A, (byte) 0x3C,
        (byte) 0xCA, (byte) 0x10, (byte) 0x76, (byte) 0xC7, (byte) 0xC8, (byte) 0x45, (byte) 0x33, (byte) 0xC3, (byte) 0x92, (byte) 0x1D, (byte) 0x2B, (byte) 0x1C, (byte) 0x8F, (byte) 0x6F, (byte) 0x05, (byte) 0x07,
        (byte) 0x38, (byte) 0x57, (byte) 0x51, (byte) 0xD6, (byte) 0xDA, (byte) 0x2D, (byte) 0xB3, (byte) 0xC6, (byte) 0x2E, (byte) 0x64, (byte) 0x32, (byte) 0x1E, (byte) 0x43, (byte) 0xB1, (byte) 0x5D, (byte) 0xE1,
        (byte) 0xBB, (byte) 0x8E, (byte) 0x9D, (byte) 0x72, (byte) 0x77, (byte) 0xF2, (byte) 0x27, (byte) 0xC9, (byte) 0x7F, (byte) 0x9E, (byte) 0xAA, (byte) 0x6A, (byte) 0x2F, (byte) 0x6C, (byte) 0xF9, (byte) 0x48,
        (byte) 0xE7, (byte) 0xA0, (byte) 0x09, (byte) 0x56, (byte) 0xB8, (byte) 0xBD, (byte) 0x20, (byte) 0x41, (byte) 0xCD, (byte) 0x95, (byte) 0x80, (byte) 0xD7, (byte) 0x23, (byte) 0x0C, (byte) 0x42, (byte) 0xE5,
        (byte) 0xAE, (byte) 0x8B, (byte) 0x7D, (byte) 0xBC, (byte) 0x54, (byte) 0x39, (byte) 0xBF, (byte) 0x65, (byte) 0x01, (byte) 0x88, (byte) 0xE0, (byte) 0x7B, (byte) 0xB6, (byte) 0x16, (byte) 0x18, (byte) 0x4B,
        (byte) 0xCC, (byte) 0x22, (byte) 0x5A, (byte) 0xB5, (byte) 0xEB, (byte) 0xFC, (byte) 0xF8, (byte) 0x9B, (byte) 0x4E, (byte) 0xE6, (byte) 0xA8, (byte) 0xBE, (byte) 0x67, (byte) 0x73, (byte) 0x97, (byte) 0x94,
        (byte) 0x00, (byte) 0x62, (byte) 0xB4, (byte) 0xD2, (byte) 0x21, (byte) 0x25, (byte) 0x11, (byte) 0x82, (byte) 0xDB, (byte) 0x93, (byte) 0x02, (byte) 0x84, (byte) 0x7C, (byte) 0xD3, (byte) 0xB0, (byte) 0xA3,
        (byte) 0x91, (byte) 0xA7, (byte) 0xF7, (byte) 0x55, (byte) 0x70, (byte) 0x7A, (byte) 0x08, (byte) 0x75, (byte) 0x8A, (byte) 0x53, (byte) 0x79, (byte) 0xFB, (byte) 0x9F, (byte) 0x46, (byte) 0xF5, (byte) 0x83,
        (byte) 0xD8, (byte) 0x0E, (byte) 0xE9, (byte) 0xED, (byte) 0x12, (byte) 0xD1, (byte) 0xDF, (byte) 0xF0, (byte) 0x37, (byte) 0x2A, (byte) 0x44, (byte) 0x19, (byte) 0x9A, (byte) 0x31, (byte) 0xCF, (byte) 0xA1,
        (byte) 0xAF, (byte) 0xE3, (byte) 0x3B, (byte) 0x1A, (byte) 0x4C, (byte) 0x78, (byte) 0xC2, (byte) 0x60, (byte) 0xEE, (byte) 0x98, (byte) 0x6B, (byte) 0x0D, (byte) 0x99, (byte) 0xEA, (byte) 0xC5, (byte) 0xAC,
    };

    private static final int KEY0_DEFAULT = 0x2345;
    private static final int KEY1_DEFAULT = 0x7f8d;
    private static final int KEY0_MOD = 0xffd9;
    private static final int KEY1_MOD = 0xfff1;

    // Archivos sin cifrar en la version japonesa (MHP2G_JP)
    private static final int[] EXCEPCIONES_JP = {22, 23, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36, 37, 38, 39, 40, 41, 42};

    interface Progreso {
        void avance(long hecho, long total);
    }

    private long key0, key1;

    private DataCipher(long lba) {
        key0 = lba >> 16;
        if (key0 == 0) {
            key0 = KEY0_DEFAULT;
        }
        key1 = lba & 0xffff;
        if (key1 == 0) {
            key1 = KEY1_DEFAULT;
        }
    }

    /** Descifra buf[off, off+len) en el sitio. len debe ser multiplo de 4. */
    private void descifrar(byte[] buf, int off, int len) {
        for (int i = off; i < off + len; i++) {
            buf[i] = DECODE[buf[i] & 0xFF];
        }
        for (int i = off; i < off + len; i += 4) {
            key0 = (key0 * KEY0_DEFAULT) % KEY0_MOD;
            key1 = (key1 * KEY1_DEFAULT) % KEY1_MOD;
            int k = (int) ((key0 << 16) + key1);
            int w = (buf[i] & 0xFF) | ((buf[i + 1] & 0xFF) << 8)
                    | ((buf[i + 2] & 0xFF) << 16) | ((buf[i + 3] & 0xFF) << 24);
            w ^= k;
            buf[i] = (byte) w;
            buf[i + 1] = (byte) (w >> 8);
            buf[i + 2] = (byte) (w >> 16);
            buf[i + 3] = (byte) (w >> 24);
        }
    }

    private static boolean esExcepcion(int i) {
        for (int e : EXCEPCIONES_JP) {
            if (e == i) {
                return true;
            }
        }
        return false;
    }

    private static int leerInt(byte[] b, int o) {
        return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8) | ((b[o + 2] & 0xFF) << 16) | ((b[o + 3] & 0xFF) << 24);
    }

    /**
     * Descifra en el sitio un DATA.BIN que esta dentro de un archivo (por ejemplo, dentro de la ISO).
     * base = posicion del DATA.BIN en el archivo, size = su tamano.
     */
    static void descifrarDataBin(RandomAccessFile f, long base, long size, Progreso p) throws IOException {
        byte[] cab = new byte[4];
        f.seek(base);
        f.readFully(cab);
        new DataCipher(0).descifrar(cab, 0, 4);
        long tocBloques = leerInt(cab, 0) & 0xFFFFFFFFL;
        long tocBytes = tocBloques * 2048;
        if (tocBloques < 1 || tocBytes > 4L * 1024 * 1024 || tocBytes > size) {
            throw new IOException("El DATA.BIN no parece un DATA.BIN cifrado de MHP2G.");
        }
        byte[] tocRaw = new byte[(int) tocBytes];
        f.seek(base);
        f.readFully(tocRaw);
        new DataCipher(0).descifrar(tocRaw, 0, tocRaw.length);
        int n = tocRaw.length / 4;
        long[] toc = new long[n];
        for (int i = 0; i < n; i++) {
            toc[i] = leerInt(tocRaw, i * 4) & 0xFFFFFFFFL;
        }
        long finBloques = size / 2048;
        int cuantos = -1;
        for (int i = 0; i < n; i++) {
            if (toc[i] == finBloques) {
                cuantos = i;
                break;
            }
        }
        if (cuantos < 1) {
            throw new IOException("No pude leer la tabla de archivos del DATA.BIN.");
        }
        f.seek(base);
        f.write(tocRaw);

        byte[] buf = new byte[1 << 20];
        long hecho = 0;
        for (int i = 0; i < cuantos; i++) {
            long ini = toc[i] * 2048;
            long fin = toc[i + 1] * 2048;
            if (fin < ini || fin > size) {
                throw new IOException("Tabla de archivos incorrecta en el DATA.BIN.");
            }
            if (!esExcepcion(i)) {
                DataCipher c = new DataCipher(toc[i]);
                long pos = ini;
                while (pos < fin) {
                    int m = (int) Math.min(buf.length, fin - pos);
                    f.seek(base + pos);
                    f.readFully(buf, 0, m);
                    c.descifrar(buf, 0, m);
                    f.seek(base + pos);
                    f.write(buf, 0, m);
                    pos += m;
                }
            }
            hecho = fin;
            if (p != null && (i % 16 == 0 || i == cuantos - 1)) {
                p.avance(hecho, size);
            }
        }
    }
}
