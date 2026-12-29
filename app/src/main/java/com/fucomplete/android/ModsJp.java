package com.fucomplete.android;

import android.content.Context;
import java.io.*;

/** Gathering Node Indicators (reubicado para no chocar con la cámara) en el EBOOT japonés. */
final class ModsJp {
    static void nodos(Context ctx, File iso) throws IOException {
        try (RandomAccessFile f = new RandomAccessFile(iso, "rw")) {
            long[] loc = IsoReader.buscar(f, "PSP_GAME/SYSDIR/EBOOT.BIN");
            if (loc == null) throw new IOException("EBOOT.BIN?");
            byte[] eb = new byte[(int) loc[1]];
            f.seek(loc[0]);
            f.readFully(eb);
            if (leer(eb, 0) != 0x464C457F || leer(eb, pos(0x08845C94)) != 0x3C020894
                    || leer(eb, pos(0x08845C98)) != 0x94458B88) {
                throw new IOException(Idioma.t("Nodos de recolección: ejecutable no reconocido.", "Gathering nodes: unknown executable."));
            }
            try (DataInputStream in = new DataInputStream(ctx.getAssets().open("mods/GATHERING_JP.bin"))) {
                byte[] par = new byte[8];
                while (in.available() >= 8) {
                    in.readFully(par);
                    int dir = leer(par, 0);
                    if (dir >= 0x08900000 && leer(eb, pos(dir)) != 0) {
                        throw new IOException(Idioma.t("Nodos de recolección: la zona de memoria no está libre.", "Gathering nodes: the memory area is not free."));
                    }
                    System.arraycopy(par, 4, eb, pos(dir), 4);
                }
            }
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
}
