package com.fucomplete.android;

import java.io.IOException;
import java.io.RandomAccessFile;

/** Lector minimo de ISO 9660: localiza un archivo por su ruta. */
final class IsoReader {

    private static final int SECTOR = 2048;

    private IsoReader() {
    }

    private static long leerInt(byte[] b, int o) {
        return (b[o] & 0xFFL) | ((b[o + 1] & 0xFFL) << 8) | ((b[o + 2] & 0xFFL) << 16) | ((b[o + 3] & 0xFFL) << 24);
    }

    /** Devuelve {posicion en bytes, tamano} del archivo, o null si no existe. Ruta tipo "PSP_GAME/USRDIR/DATA.BIN". */
    static long[] buscar(RandomAccessFile f, String ruta) throws IOException {
        byte[] pvd = new byte[SECTOR];
        f.seek(16L * SECTOR);
        f.readFully(pvd);
        if (pvd[0] != 1 || pvd[1] != 'C' || pvd[2] != 'D' || pvd[3] != '0' || pvd[4] != '0' || pvd[5] != '1') {
            return null;
        }
        long lba = leerInt(pvd, 156 + 2);
        long tam = leerInt(pvd, 156 + 10);
        String[] partes = ruta.split("/");
        for (int p = 0; p < partes.length; p++) {
            if (partes[p].isEmpty()) {
                continue;
            }
            if (tam <= 0 || tam > 16L * 1024 * 1024) {
                return null;
            }
            byte[] dir = new byte[(int) tam];
            f.seek(lba * SECTOR);
            f.readFully(dir);
            boolean ultimo = (p == partes.length - 1);
            boolean hallado = false;
            int pos = 0;
            while (pos < dir.length) {
                int len = dir[pos] & 0xFF;
                if (len == 0) {
                    pos = (pos / SECTOR + 1) * SECTOR;
                    continue;
                }
                int nl = dir[pos + 32] & 0xFF;
                String nombre = new String(dir, pos + 33, nl, "US-ASCII");
                int pv = nombre.indexOf(';');
                if (pv >= 0) {
                    nombre = nombre.substring(0, pv);
                }
                boolean esDir = (dir[pos + 25] & 2) != 0;
                if (nombre.equalsIgnoreCase(partes[p]) && esDir != ultimo) {
                    lba = leerInt(dir, pos + 2);
                    tam = leerInt(dir, pos + 10);
                    hallado = true;
                    break;
                }
                pos += len;
            }
            if (!hallado) {
                return null;
            }
        }
        return new long[]{lba * SECTOR, tam};
    }
}
