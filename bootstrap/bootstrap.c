#include <jni.h>

extern const unsigned char jl_zip[], jl_zip_fim[];

JNIEXPORT jbyteArray JNICALL
Java_ao_julogic_terminal_ambiente_Bootstrap_zip(JNIEnv *env, jobject obj) {
    (void) obj;
    jsize n = (jsize) (jl_zip_fim - jl_zip);
    jbyteArray r = (*env)->NewByteArray(env, n);
    if (r) (*env)->SetByteArrayRegion(env, r, 0, n, (const jbyte *) jl_zip);
    return r;
}

/* Acesso direto aos dados da biblioteca, sem os copiar para a memória Java. */
JNIEXPORT jobject JNICALL
Java_ao_julogic_terminal_ambiente_Bootstrap_buffer(JNIEnv *env, jobject obj) {
    (void) obj;
    return (*env)->NewDirectByteBuffer(env, (void *) jl_zip, (jlong) (jl_zip_fim - jl_zip));
}
