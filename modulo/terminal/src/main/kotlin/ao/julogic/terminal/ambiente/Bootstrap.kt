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

package ao.julogic.terminal.ambiente

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.ByteBuffer

/** Zip do ambiente base, embutido em `libtermux-bootstrap.so` (gerada pelo workflow). */
internal object Bootstrap {
    private external fun buffer(): ByteBuffer
    private external fun zip(): ByteArray

    /** Lê o zip diretamente da biblioteca; `zip()` só existe para bibliotecas antigas. */
    fun abrir(): InputStream = try {
        Leitor(buffer())
    } catch (e: UnsatisfiedLinkError) {
        ByteArrayInputStream(zip())
    }

    private class Leitor(private val dados: ByteBuffer) : InputStream() {
        override fun available(): Int = dados.remaining() // usado para medir o progresso
        override fun read(): Int = if (dados.hasRemaining()) dados.get().toInt() and 0xFF else -1

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            if (!dados.hasRemaining()) return -1
            val n = minOf(len, dados.remaining())
            dados.get(b, off, n)
            return n
        }
    }

    val incluido: Boolean by lazy {
        try {
            System.loadLibrary("termux-bootstrap")
            true
        } catch (e: UnsatisfiedLinkError) {
            false // ainda não foi compilada: o terminal usa o shell do Android
        }
    }
}
