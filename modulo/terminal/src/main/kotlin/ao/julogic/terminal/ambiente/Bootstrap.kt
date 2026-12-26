package ao.julogic.terminal.ambiente

/** Zip do ambiente base, embutido em `libtermux-bootstrap.so` (gerada pelo workflow). */
internal object Bootstrap {
    external fun zip(): ByteArray

    val incluido: Boolean by lazy {
        try {
            System.loadLibrary("termux-bootstrap")
            true
        } catch (e: UnsatisfiedLinkError) {
            false // ainda não foi compilada: o terminal usa o shell do Android
        }
    }
}
