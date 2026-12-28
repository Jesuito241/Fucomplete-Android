package com.fucomplete.android;

/** Estado compartido del parcheo: lo escribe el servicio y lo lee la pantalla (sobrevive a recrear la Activity). */
final class PatchState {
    static volatile boolean ejecutando = false;
    static volatile boolean terminado = false;
    static volatile int paso = 0;
    static volatile int total = 5;
    static volatile String etapa = "";
    static volatile int progreso = 0;      // 0..1000
    static volatile long hecho = 0;
    static volatile long totalBytes = 0;
    static volatile String resultado = null;

    private PatchState() {
    }

    static void reiniciar() {
        ejecutando = true;
        terminado = false;
        paso = 0;
        total = 5;
        etapa = "Preparando...";
        progreso = 0;
        hecho = 0;
        totalBytes = 0;
        resultado = null;
    }
}
