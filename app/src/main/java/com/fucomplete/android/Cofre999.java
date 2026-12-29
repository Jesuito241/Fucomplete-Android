package com.fucomplete.android;

import java.io.*;

/**
 * Cofre de 999 espacios. Se escriben solo los bytes que cambian, asi funciona tambien
 * sobre la ISO en espanol (el .xdelta comprobaba el hash y fallaba tras traducirla).
 */
final class Cofre999 {
    // posicion en la ISO de FUComplete 1.4.0, bytes nuevos
    private static final String[][] CAMBIOS = {
            {"3077f0", "e703"},
            {"3101f4", "e703"},
            {"31021c", "e703"},
            {"3102b0", "e703"},
            {"cd6b7fd", "34117c2600401863000324640041280a1061"},
            {"cdd2f4c", "e703"},
            {"cdd9414", "e703"}
    };

    static void aplicar(File iso) throws IOException {
        try (RandomAccessFile f = new RandomAccessFile(iso, "rw")) {
            if (f.length() != 796008448L) {
                throw new IOException(Idioma.t("Cofre de 999: ISO no reconocida.", "999 item box: unknown ISO."));
            }
            for (String[] c : CAMBIOS) {
                byte[] b = new byte[c[1].length() / 2];
                for (int i = 0; i < b.length; i++) {
                    b[i] = (byte) Integer.parseInt(c[1].substring(2 * i, 2 * i + 2), 16);
                }
                f.seek(Long.parseLong(c[0], 16));
                f.write(b);
            }
        }
    }
}
