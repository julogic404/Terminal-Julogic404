/*
 * Copyright 2026 JuLogic 404
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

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
