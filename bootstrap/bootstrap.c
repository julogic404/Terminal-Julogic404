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
