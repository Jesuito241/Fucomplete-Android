package com.fucomplete.android;

import android.content.Context;
import java.util.Locale;

/** Idioma de la app: español o inglés. */
final class Idioma {
    static boolean en;

    static void cargar(Context c) {
        String porDefecto = Locale.getDefault().getLanguage().equals("es") ? "es" : "en";
        en = "en".equals(c.getSharedPreferences("fuc", Context.MODE_PRIVATE).getString("idioma", porDefecto));
    }

    static String t(String es, String ingles) {
        return en ? ingles : es;
    }
}
