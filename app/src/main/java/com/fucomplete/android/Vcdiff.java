package com.fucomplete.android;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Utilidades para parches VCDIFF (xdelta3).
 * quitarSecundaria: reescribe un parche sin compresion secundaria (LZMA) para que el
 * xdelta3 nativo de la app (sin LZMA) pueda aplicarlo.
 */
final class Vcdiff {

    interface Descompresor {
        byte[] descomprimir(byte[] datos, int off, int len, int tamSalida) throws IOException;
    }

    private Vcdiff() {
    }

    private static final class Lector {
        final byte[] b;
        int pos;

        Lector(byte[] b, int pos) {
            this.b = b;
            this.pos = pos;
        }

        int byteSiguiente() throws IOException {
            if (pos >= b.length) {
                throw new IOException("Parche xdelta incompleto.");
            }
            return b[pos++] & 0xFF;
        }

        long varint() throws IOException {
            long v = 0;
            for (int i = 0; i < 10; i++) {
                int x = byteSiguiente();
                v = (v << 7) | (x & 0x7F);
                if ((x & 0x80) == 0) {
                    return v;
                }
            }
            throw new IOException("Numero invalido en el parche xdelta.");
        }

        byte[] bytes(int n) throws IOException {
            if (n < 0 || pos + n > b.length) {
                throw new IOException("Parche xdelta incompleto.");
            }
            byte[] r = new byte[n];
            System.arraycopy(b, pos, r, 0, n);
            pos += n;
            return r;
        }
    }

    static void escribirVarint(ByteArrayOutputStream o, long v) {
        int n = 1;
        for (long t = v >> 7; t != 0; t >>= 7) {
            n++;
        }
        for (int i = n - 1; i >= 0; i--) {
            int x = (int) ((v >> (7 * i)) & 0x7F);
            if (i != 0) {
                x |= 0x80;
            }
            o.write(x);
        }
    }

    private static int largoVarint(long v) {
        int n = 1;
        for (long t = v >> 7; t != 0; t >>= 7) {
            n++;
        }
        return n;
    }

    /** Id del compresor secundario declarado en la cabecera (1 = DJW, 2 = LZMA, 16 = FGK) o 0 si no usa. */
    static int idSecundaria(byte[] p) {
        if (p.length > 5 && (p[4] & 1) != 0) {
            return p[5] & 0xFF;
        }
        return 0;
    }

    /** Texto de la cabecera de aplicacion del parche, o null si no tiene. */
    static String appHeader(byte[] p) {
        try {
            if (p.length < 6 || (p[4] & 4) == 0) {
                return null;
            }
            Lector r = new Lector(p, 5);
            if ((p[4] & 1) != 0) {
                r.byteSiguiente();
            }
            int l = (int) r.varint();
            byte[] app = r.bytes(l);
            return new String(app, "UTF-8");
        } catch (IOException e) {
            return null;
        }
    }

    /** True si el parche declara compresion secundaria en su cabecera. */
    static boolean usaSecundaria(byte[] p) {
        return p.length > 5 && (p[4] & 1) != 0;
    }

    static byte[] quitarSecundaria(byte[] p, Descompresor dec) throws IOException {
        if (p.length < 5 || (p[0] & 0xFF) != 0xD6 || (p[1] & 0xFF) != 0xC3 || (p[2] & 0xFF) != 0xC4) {
            throw new IOException("El archivo no es un parche xdelta/VCDIFF.");
        }
        int hi = p[4] & 0xFF;
        if ((hi & 1) == 0) {
            return p;
        }
        if ((hi & 2) != 0) {
            throw new IOException("El parche usa una tabla de codigos propia (no soportado).");
        }
        Lector r = new Lector(p, 5);
        r.byteSiguiente(); // identificador del compresor secundario
        ByteArrayOutputStream out = new ByteArrayOutputStream(p.length + 64);
        out.write(0xD6);
        out.write(0xC3);
        out.write(0xC4);
        out.write(p[3]);
        out.write(hi & ~1);
        if ((hi & 4) != 0) {
            long l = r.varint();
            byte[] app = r.bytes((int) l);
            escribirVarint(out, l);
            out.write(app, 0, app.length);
        }

        while (r.pos < p.length) {
            int wi = r.byteSiguiente();
            out.write(wi);
            if ((wi & 3) != 0) {
                escribirVarint(out, r.varint()); // tamano del segmento fuente
                escribirVarint(out, r.varint()); // posicion del segmento fuente
            }
            long dl = r.varint();
            int fin = r.pos + (int) dl;
            long tl = r.varint();
            int di = r.byteSiguiente();
            long l1 = r.varint();
            long l2 = r.varint();
            long l3 = r.varint();
            byte[] adler = null;
            if ((wi & 4) != 0) {
                adler = r.bytes(4);
            }
            byte[] s1 = seccion(r, (int) l1, (di & 1) != 0, dec);
            byte[] s2 = seccion(r, (int) l2, (di & 2) != 0, dec);
            byte[] s3 = seccion(r, (int) l3, (di & 4) != 0, dec);
            if (r.pos != fin) {
                throw new IOException("Ventana de parche mal formada.");
            }
            long nuevoDl = largoVarint(tl) + 1 + largoVarint(s1.length) + largoVarint(s2.length)
                    + largoVarint(s3.length) + (adler != null ? 4 : 0) + s1.length + s2.length + s3.length;
            escribirVarint(out, nuevoDl);
            escribirVarint(out, tl);
            out.write(0);
            escribirVarint(out, s1.length);
            escribirVarint(out, s2.length);
            escribirVarint(out, s3.length);
            if (adler != null) {
                out.write(adler, 0, 4);
            }
            out.write(s1, 0, s1.length);
            out.write(s2, 0, s2.length);
            out.write(s3, 0, s3.length);
        }
        return out.toByteArray();
    }

    private static byte[] seccion(Lector r, int largo, boolean comprimida, Descompresor dec) throws IOException {
        if (!comprimida) {
            return r.bytes(largo);
        }
        int fin = r.pos + largo;
        long tamSalida = r.varint();
        int ini = r.pos;
        byte[] res = dec.descomprimir(r.b, ini, fin - ini, (int) tamSalida);
        r.pos = fin;
        return res;
    }
}
