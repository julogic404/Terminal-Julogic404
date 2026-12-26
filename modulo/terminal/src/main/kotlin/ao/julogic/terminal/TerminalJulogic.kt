package ao.julogic.terminal

import android.os.Build

/** Um comando do shell que pede algo à app (ex.: `executar`). */
data class ComandoApp(val nome: String, val descricao: String)

/**
 * O que cada projeto pode personalizar. Definir em [TerminalJulogic.config] antes de abrir o
 * terminal (por exemplo, no início do `onCreate` da atividade principal).
 */
data class ConfigTerminal(
    val nome: String = "julogic404",
    /** Texto do banner. Com letras sem desenho próprio é mostrado em texto simples. */
    val marca: String = "JuLogic404",
    val repositorio: String = "https://github.com/julogic404",
    val shell: String = "/system/bin/sh",
    val linhasHistorico: Int = 3000,
    val maxSessoes: Int = 8,
    val comandos: List<ComandoApp> = emptyList(),
)

object TerminalJulogic {
    @Volatile var config = ConfigTerminal()

    /** A biblioteca do emulador exige Android 7.0. */
    const val API_MINIMA = 24
    val disponivel: Boolean get() = Build.VERSION.SDK_INT >= API_MINIMA
}
