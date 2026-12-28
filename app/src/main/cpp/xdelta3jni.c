/*
 * Puente JNI para ejecutar xdelta3 (linea de comandos) dentro de la app.
 * Se incluye xdelta3.c completo en esta unidad de compilacion.
 */
#include <assert.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <jni.h>

/* xdelta3.h usa static_assert (C11) sin incluir assert.h: lo definimos aqui. */
#ifndef static_assert
#define static_assert _Static_assert
#endif

#include "xdelta3.c"

JNIEXPORT jint JNICALL
Java_com_fucomplete_android_Xdelta3_run(JNIEnv *env, jclass cls, jobjectArray args, jstring logPath) {
    int argc = (int) (*env)->GetArrayLength(env, args);
    char **argv = (char **) calloc((size_t) argc + 1, sizeof(char *));
    int i;
    int ret;

    if (argv == NULL) {
        return -1;
    }
    for (i = 0; i < argc; i++) {
        jstring s = (jstring) (*env)->GetObjectArrayElement(env, args, i);
        const char *u = (*env)->GetStringUTFChars(env, s, NULL);
        argv[i] = strdup(u);
        (*env)->ReleaseStringUTFChars(env, s, u);
        (*env)->DeleteLocalRef(env, s);
    }
    argv[argc] = NULL;

    if (logPath != NULL) {
        const char *lp = (*env)->GetStringUTFChars(env, logPath, NULL);
        freopen(lp, "w", stderr);
        (*env)->ReleaseStringUTFChars(env, logPath, lp);
    }

    ret = xd3_main_cmdline(argc, argv);
    fflush(stderr);

    for (i = 0; i < argc; i++) {
        free(argv[i]);
    }
    free(argv);
    return (jint) ret;
}
