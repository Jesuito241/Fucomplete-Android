package com.fucomplete.android;

/** Motor xdelta3 nativo (compilado con el NDK). */
final class Xdelta3 {
    static {
        System.loadLibrary("xdelta3jni");
    }

    private Xdelta3() {
    }

    /** Ejecuta xdelta3 con los argumentos dados (como en la linea de comandos). Devuelve el codigo de salida. */
    static native int run(String[] args, String logPath);
}
