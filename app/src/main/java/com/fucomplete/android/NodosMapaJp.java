package com.fucomplete.android;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

/**
 * Pinta los nodos en las texturas del mapa de area (cockpit/mapN.tmh) de la ISO japonesa:
 * verde recolectar, naranja minar, amarillo bichos.
 * El metodo sigue el de Whetstone (mhfu-blacksmith, vallode; GPL-3.0, node-map.ts y map-layout.ts);
 * las posiciones se calcularon con los datos de las misiones. La Torre queda fuera.
 */
final class NodosMapaJp {

    private static final int LADO = 160;
    private static final int[][] COLORES = {{60, 220, 90}, {255, 140, 30}, {250, 220, 40}};

    /** Indice en DATA.BIN y marcas: tipo (1 digito), x, y (2 digitos hex cada uno). */
    private static final String[][] MAPAS = {
            {"5324", "0574D0584D"}, // map1
            {"5325", "2322124A3E2668502D1C01E2001F2001D2202E2206B2202E23073280782A02F2D0332D04431027360353705D3A0833C05B3E03E440644405B4A04B4D05C560565705F5C0375E0745E0576003A6303B6503566059680716A04C6C0207006D71024720717202974026760637E0658A0648B117231665414E67"}, // map2
            {"5326", "233282143623C47281622816F04A1604E1704E1E0813003132015330133401834067370263803940063410764901A4A0264E03D530195501B56045570795E0606204F650126901D6A0236D0366D07E700487604A8414723134541585C1666015C6211C6E"}, // map3
            {"5327", "2530F23F1B24C790400D0541A0752407C2702D2C0242E0522E04A3301B37029370503E0884B07E500485104D5101555016550135D049600596002161074650776A0796D0857306D75086770437A0477B04E7C16D2914C3017B3017A431884418171"}, // map4
            {"5328", "2665B27E760621304B200602003F23066290273207732023380643906F4A03B4D04B4E0745207F57040580295E0646D02B6E0836F044730887A0497B0518215B0B1580D1620E1531D1542111A3311A4017D4A14D52167641136A15D6C1257818A791567A"}, // map5
            {"5329", "2581024E2F2803B0550905D0C0631A05B3207A34047350783D07C3E0483F04C3F01A4204D42067440154601C4606352068550315A0355D04B5E0525E0586004C6506D690477203C7304677067770757804D7D02B8115D2B15E4514F4611C4C1374F12E5F16B6B"}, // map6
            {"5330", "0245F02460"}, // map7
            {"5331", "03D2204A230413104934"}, // map8
            {"5332", "0542303B240553E04642"}, // map9
            {"5334", "24B7421C7D0570B04D1205413033280282A0692A0663302E3402D3604C3D06D3E04F4004B450355502B5A06B5A02F5D067670506F042710117301D750507E151101682B14F4A1775912E5E1656911875"}, // map11
            {"5337", "08A2B0922B0922C08E2E0614505F4605F4C0614D"}, // map12
            {"5338", "05D57"}, // map13
            {"5341", "2332821436281622816F04A1604E1704E1E0813003132015330133401834067370263803940063410764901A4A0264E0195501B560795E0606204F650126901D6A0236D0366D07E700487604A8414723134541585C1666015C6211C6E"}, // map17
            {"5342", "2665B27E760621304B200602003F23066290273207732023380643906F4A03B4D04B4E0745207F57040580295E0646D02B6E0836F044730887A0497B0518215B0B1580D1620E1531D1542111A3311A4017D4A14D52167641136A15D6C1257818A791567A"}, // map19
            {"5343", "2581024E2F2803B0550905D0C0631A05B3207A34047350783D07C3E0483F04C3F01A4204D42067440154601C4606352068550315A0355D04B5E0525E0586004C6506D690477203C7304677067770757804D7D02B8115D2B15E4514F4611C4C1374F12E5F16B6B"}, // map20
            {"5344", "02A530295F0406303265"}, // map22
            {"5345", "02B410394B042501433E"}, // map23
            {"5346", "25F2623A3621B380621505F1805A1903B21018280372C011320383F0224208A550315603C5608157079580365B0696101C6205E6804269047690636C0426F0476F05C7D02781052850218705B8702288023880579212A5217E5D1146011E631196516D6A"}, // map26
            {"5347", "20D172431E02B0E0321206B1201115011160441804D190111A0261C0751E0491F06A1F02A200722602D2A02A2C02E2C0292D0273905B3A05D3E03B40057400344405C440894E0175109251017540185402855018560875608A5D0596107C6605C7D0768604B8A14F901449114794"}, // map27
            {"5348", "25C292252E25A332705727F6B27C7003F16048180471B0212703E2803E300333103D320533201D3506335026440354A04E4A0494B0724D0525007150028530355307554047550346707D690616B07C6B0326E02C710617202D73052730607602E8903E8F1411311E271378F13694"}, // map28
            {"5349", "0300503D2204A2304131049340644005B4202D4605F4A0354D027520755702B590525B05A620866606A7203C7406F7407D74035760337F132081440A13D0B1644A184571505A17D61150681726C14084"}, // map29
            {"5350", "2440924F0A2732C23A392114303C10051110732203A2D081320313705A38077390523A0523B0134801B4803A4B03F4B03B5204F5A017600206505C67046680556A0276D01E6E149301363311C3C13F50"}, // map30
    };

    static void aplicar(File iso) throws IOException {
        try (RandomAccessFile f = new RandomAccessFile(iso, "rw")) {
            long[] data = IsoReader.buscar(f, "PSP_GAME/USRDIR/DATA.BIN");
            if (data == null) throw new IOException("Falta DATA.BIN");
            for (String[] mapa : MAPAS) {
                int i = Integer.parseInt(mapa[0]);
                long ini = leer(f, data[0] + 4L * i), fin = leer(f, data[0] + 4L * (i + 1));
                byte[] t = new byte[(int) ((fin - ini) * 2048)];
                f.seek(data[0] + ini * 2048);
                f.readFully(t);
                if (pintar(t, mapa[1])) {
                    f.seek(data[0] + ini * 2048);
                    f.write(t);
                }
            }
        }
    }

    /** Devuelve false (sin tocar nada) si la textura no es la esperada, p. ej. cambiada por otro parche. */
    private static boolean pintar(byte[] t, String marcas) {
        int pixeles = 48, bytes = LADO * LADO;
        if (t.length < 48 + bytes + 16 + 1024 || t[0] != '.' || t[1] != 'T' || t[2] != 'M' || t[3] != 'H'
                || entero(t, 32) != 16 + bytes || entero(t, 36) != 1 || entero(t, 40) != 5
                || entero(t, 32 + 16 + bytes + 8) != 3) {
            return false;
        }
        int paleta = pixeles + bytes + 16;
        boolean[] usado = new boolean[256];
        for (int i = 0; i < bytes; i++) usado[t[pixeles + i] & 0xFF] = true;
        int[] libre = new int[3];
        int n = 0;
        for (int c = 0; c < 256 && n < 3; c++) if (!usado[c]) libre[n++] = c;
        if (n < 3) return false;
        for (int k = 0; k < 3; k++) {
            for (int b = 0; b < 3; b++) t[paleta + libre[k] * 4 + b] = (byte) COLORES[k][b];
            t[paleta + libre[k] * 4 + 3] = (byte) 255;
        }
        for (int m = 0; m < marcas.length(); m += 5) {
            int k = marcas.charAt(m) - '0';
            int x = Integer.parseInt(marcas.substring(m + 1, m + 3), 16);
            int y = Integer.parseInt(marcas.substring(m + 3, m + 5), 16);
            for (int py = Math.max(0, y - 1); py <= Math.min(LADO - 1, y + 1); py++) {
                for (int px = Math.max(0, x - 1); px <= Math.min(LADO - 1, x + 1); px++) {
                    // textura "swizzled": bloques de 16 x 8 pixeles
                    int bloque = (py / 8) * (LADO / 16) + px / 16;
                    t[pixeles + bloque * 128 + (py % 8) * 16 + px % 16] = (byte) libre[k];
                }
            }
        }
        return true;
    }

    private static int entero(byte[] b, int o) {
        return (b[o] & 0xFF) | (b[o + 1] & 0xFF) << 8 | (b[o + 2] & 0xFF) << 16 | (b[o + 3] & 0xFF) << 24;
    }

    private static long leer(RandomAccessFile f, long pos) throws IOException {
        f.seek(pos);
        return Integer.reverseBytes(f.readInt()) & 0xFFFFFFFFL;
    }
}
