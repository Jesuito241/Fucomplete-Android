package com.fucomplete.android;

/** Opciones de CONFIG.BIN (generado a partir del config.json de FUComplete 1.4.0). */
final class Opciones {
    static final class Opcion {
        final int offset; final String titulo; final String desc; final String[] etiquetas; final byte[][] datos;
        Opcion(int offset, String titulo, String desc, String[] etiquetas, byte[][] datos) {
            this.offset = offset; this.titulo = titulo; this.desc = desc; this.etiquetas = etiquetas; this.datos = datos;
        }
    }

    static Opcion[] lista() {
        java.util.List<Opcion> r = new java.util.ArrayList<>();
        for (Opcion o : todas()) {
            if (!(Edicion.SIN_VIDA && o.offset == Edicion.OFFSET_VIDA)) r.add(o);
        }
        return r.toArray(new Opcion[0]);
    }

    private static Opcion[] todas() {
        return new Opcion[]{
        new Opcion(0x3E,
            Idioma.t("Vida del monstruo", "Monster health"),
            Idioma.t("Escribe en pantalla el nombre y la vida de un monstruo grande. Se pone en rojo cuando le queda poca. Apaga el truco CWCheat de HP.", "Shows the name and health of one large monster. Turns red when it is low. Turn off the HP CWCheat."),
            new String[]{Idioma.t("Desactivar", "Off"), Idioma.t("Activar", "On")},
            new byte[][]{{(byte) 0x00}, {(byte) 0x01}}),
        new Opcion(0x3F,
            Idioma.t("Números de daño", "Damage numbers"),
            Idioma.t("Cada vez que golpeas, aparece sobre el monstruo cuánto daño hiciste.", "Every hit shows how much damage you dealt over the monster."),
            new String[]{Idioma.t("Desactivar", "Off"), Idioma.t("Activar", "On")},
            new byte[][]{{(byte) 0x00}, {(byte) 0x01}}),
        new Opcion(0x3D,
            Idioma.t("Cámara de objetivo", "Target camera"),
            Idioma.t("En la misión: L + arriba la activa, L mira al monstruo, L + izquierda/derecha cambia de objetivo y L + abajo la desactiva.", "In a quest: L + Up enables it, L faces the monster, L + Left/Right changes target and L + Down disables it."),
            new String[]{Idioma.t("Desactivar", "Off"), Idioma.t("Activar", "On")},
            new byte[][]{{(byte) 0x00}, {(byte) 0x01}}),
        new Opcion(0x10,
            Idioma.t("Activar mods (File Replacer)", "Enable mods (File Replacer)"),
            Idioma.t("Permite que el juego use los archivos de la pestaña Mods. Sin esto, los mods no se ven.", "Lets the game use the files from the Mods tab. Without it, mods do not show."),
            new String[]{Idioma.t("Desactivar", "Off"), Idioma.t("Activar", "On")},
            new byte[][]{{(byte) 0x00}, {(byte) 0x01}}),
        new Opcion(0x11,
            Idioma.t("Qué partida guardada usar", "Which save to use"),
            Idioma.t("Elige de qué versión del juego se carga tu partida: japonesa, americana o europea.", "Choose which game version your save is loaded from: Japanese, American or European."),
            new String[]{Idioma.t("ULJM05500 (JP)", "ULJM05500 (JP)"), Idioma.t("ULUS10391 (US)", "ULUS10391 (US)"), Idioma.t("ULES01213 (EU)", "ULES01213 (EU)")},
            new byte[][]{{(byte) 0x00}, {(byte) 0x01}, {(byte) 0x02}}),
        new Opcion(0x12,
            Idioma.t("Ataque real de las armas", "True weapon attack"),
            Idioma.t("El juego infla los números de ataque. Esto te muestra el valor verdadero.", "The game inflates attack numbers. This shows the real value."),
            new String[]{Idioma.t("Desactivar", "Off"), Idioma.t("Activar", "On")},
            new byte[][]{{(byte) 0x00}, {(byte) 0x01}}),
        new Opcion(0x13,
            Idioma.t("Música de Monster Hunter Dos", "Monster Hunter Dos music"),
            Idioma.t("Cambia la música de combate de varias zonas por la del juego Dos.", "Replaces battle music in several areas with the Dos soundtrack."),
            new String[]{Idioma.t("Desactivar", "Off"), Idioma.t("Activar", "On")},
            new byte[][]{{(byte) 0x00}, {(byte) 0x01}}),
        new Opcion(0x14,
            Idioma.t("Vista más amplia", "Wider view"),
            Idioma.t("Cuanto más alto el nivel, más ves a los lados (campo de visión).", "The higher the level, the more you see around you (field of view)."),
            new String[]{Idioma.t("Normal", "Normal"), Idioma.t("Poco", "Slight"), Idioma.t("Medio", "Medium"), Idioma.t("Mucho", "Wide")},
            new byte[][]{{(byte) 0x5F, (byte) 0x3F}, {(byte) 0x6F, (byte) 0x3F}, {(byte) 0x7F, (byte) 0x3F}, {(byte) 0x8F, (byte) 0x3F}}),
        new Opcion(0x16,
            Idioma.t("Altura inicial de la cámara", "Starting camera height"),
            Idioma.t("Hacia dónde mira la cámara al empezar la misión: 1 al suelo, 5 al cielo.", "Where the camera looks when a quest starts: 1 ground, 5 sky."),
            new String[]{Idioma.t("1", "1"), Idioma.t("2", "2"), Idioma.t("3", "3"), Idioma.t("4 (normal)", "4 (default)"), Idioma.t("5", "5")},
            new byte[][]{{(byte) 0x00}, {(byte) 0x01}, {(byte) 0x02}, {(byte) 0x03}, {(byte) 0x04}}),
        new Opcion(0x17,
            Idioma.t("Tamaño del minimapa", "Minimap size"),
            Idioma.t("Hace el mapa pequeño para que tape menos la pantalla.", "Makes the map smaller so it covers less screen."),
            new String[]{Idioma.t("100%", "100%"), Idioma.t("75%", "75%"), Idioma.t("50%", "50%")},
            new byte[][]{{(byte) 0x00}, {(byte) 0x01}, {(byte) 0x02}}),
        new Opcion(0x18,
            Idioma.t("Cuerno de caza mejorado", "Improved Hunting Horn"),
            Idioma.t("Las notas solo se borran al guardar el arma y algunos golpes hacen más daño.", "Notes only clear when you sheathe, and some hits deal more damage."),
            new String[]{Idioma.t("Desactivar", "Off"), Idioma.t("Activar", "On")},
            new byte[][]{{(byte) 0x00}, {(byte) 0x01}}),
        new Opcion(0x19,
            Idioma.t("Matar antes a Lao-Shan y Shen", "Kill Lao-Shan and Shen early"),
            Idioma.t("En la Fortaleza puedes derrotarlos antes de llegar al área 5.", "In the Fortress you can defeat them before area 5."),
            new String[]{Idioma.t("Desactivar", "Off"), Idioma.t("Activar", "On")},
            new byte[][]{{(byte) 0x00}, {(byte) 0x01}}),
        new Opcion(0x1A,
            Idioma.t("Cofre completo en el Gremio", "Full chest at the Guild Hall"),
            Idioma.t("Permite cambiar tu equipo desde el cofre del Gremio. Solo sin conexión.", "Lets you change equipment from the Guild Hall chest. Offline only."),
            new String[]{Idioma.t("Desactivar", "Off"), Idioma.t("Activar", "On")},
            new byte[][]{{(byte) 0x00}, {(byte) 0x01}}),
        new Opcion(0x1B,
            Idioma.t("Bebida del Gremio", "Guild drink"),
            Idioma.t("Siéntate a la mesa del Gremio y pulsa Círculo para ganar vida y aguante extra según tus cocineros.", "Sit at the Guild table and press Circle for extra health and stamina based on your chefs."),
            new String[]{Idioma.t("Desactivar", "Off"), Idioma.t("Activar", "On")},
            new byte[][]{{(byte) 0x00}, {(byte) 0x01}}),
        };
    }
}
