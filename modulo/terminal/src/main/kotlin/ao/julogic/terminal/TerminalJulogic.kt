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

package ao.julogic.terminal

import android.os.Build

/** Um comando do shell que pede algo à app (ex.: `executar`). */
data class ComandoApp(val nome: String, val descricao: String)

/**
 * O que cada projeto pode personalizar. Definir em [TerminalJulogic.config] antes de abrir o
 * terminal (por exemplo, no início do `onCreate` da atividade principal).
 */
data class ConfigTerminal(
    val nome: String = "Julogic404",
    /** Texto do banner. Com letras sem desenho próprio é mostrado em texto simples. */
    val marca: String = "JuLogic404",
    val repositorio: String = "https://github.com/julogic404/Terminal-Julogic404",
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
