package ao.julogic.terminal.ui

/** Implementado pelo fragmento (ou atividade) que aloja um [FragmentTerminal]. */
interface AnfitriaoTerminal {
    /** Fechou-se a última sessão do grupo. */
    fun terminalTerminou()

    /** Comando da app enviado pelo shell (ver ConfigTerminal.comandos). */
    fun terminalComando(comando: String)
}
