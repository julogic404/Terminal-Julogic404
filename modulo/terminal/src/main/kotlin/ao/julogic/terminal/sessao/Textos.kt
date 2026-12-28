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

package ao.julogic.terminal.sessao

import ao.julogic.terminal.ConfigTerminal

/** Banner, boas-vindas e ajuda, gerados a partir da configuração do projeto. */
internal object Textos {

    /**
     * Letras do banner em "pixels" (# = aceso). Duas linhas de pixels formam uma linha de texto
     * com meios-blocos, por isso o banner tem 4 linhas e cabe num telemóvel em vertical.
     */
    private val GLIFOS: Map<Char, List<String>> = mapOf(
        'J' to listOf("..#", "..#", "..#", "..#", "#.#", "###", "...", "..."),
        'u' to listOf("...", "...", "#.#", "#.#", "#.#", "###", "...", "..."),
        'L' to listOf("#..", "#..", "#..", "#..", "#..", "###", "...", "..."),
        'o' to listOf("...", "...", "###", "#.#", "#.#", "###", "...", "..."),
        'g' to listOf("...", "...", "###", "#.#", "#.#", "###", "..#", "##."),
        'i' to listOf("#", ".", "#", "#", "#", "#", ".", "."),
        'c' to listOf("...", "...", "###", "#..", "#..", "###", "...", "..."),
        '4' to listOf("#.#", "#.#", "###", "..#", "..#", "..#", "...", "..."),
        '0' to listOf("###", "#.#", "#.#", "#.#", "#.#", "###", "...", "..."),
    )

    private const val ALTURA_PIXELS = 8
    private const val VERDE = "\u001B[1;32m"
    private const val FIM = "\u001B[0m"

    private fun temDesenho(marca: String) = marca.isNotEmpty() && marca.all { it in GLIFOS }

    /** Terminais com menos colunas que isto mostram só o nome. */
    fun larguraMinima(marca: String): Int =
        if (temDesenho(marca)) marca.sumOf { GLIFOS.getValue(it)[0].length } + marca.length else 0

    private fun banner(marca: String): String {
        if (!temDesenho(marca)) return VERDE + marca + FIM
        val colunas = ArrayList<BooleanArray>()
        marca.forEachIndexed { n, letra ->
            val glifo = GLIFOS.getValue(letra)
            for (x in glifo[0].indices) colunas += BooleanArray(ALTURA_PIXELS) { y -> glifo[y][x] == '#' }
            if (n < marca.length - 1) colunas += BooleanArray(ALTURA_PIXELS)
        }
        return (0 until ALTURA_PIXELS / 2).joinToString("\n") { k ->
            val linha = buildString {
                for (c in colunas) {
                    val cima = c[2 * k]
                    val baixo = c[2 * k + 1]
                    append(if (cima && baixo) '█' else if (cima) '▀' else if (baixo) '▄' else ' ')
                }
            }
            VERDE + linha.trimEnd() + FIM
        }
    }

    fun abertura(config: ConfigTerminal, curto: Boolean): String = buildString {
        append(if (curto) VERDE + config.marca + FIM else banner(config.marca))
        append("\n\nBem-vindo ao Terminal ${config.nome}!\n")
        append("\nRepositório:\n ${config.repositorio}\n")
        append("\nComeçar:\n - Ir para a pasta dos projetos:  projetos\n - Lista de comandos:  help\n")
    }

    fun ajuda(config: ConfigTerminal): String = buildString {
        append("Comandos do ${config.nome}:\n")
        append(" help         esta ajuda\n")
        append(" projetos     vai para a pasta dos projetos\n")
        config.comandos.forEach { append(" ${it.nome.padEnd(12)} ${it.descricao}\n") }
        append(" clear        limpa o ecrã\n exit         termina a sessão\n")
        append("\nSessões:  + cria outra; toque longo no separador muda o nome.\n")
        append("Teclas:   CTRL/ALT valem para a próxima tecla (toque longo fixa);\n")
        append("          deslize — para cima para escrever |.\n")
        append("Volume -  funciona como CTRL.\n")
        append("Atalhos com teclado físico (Ctrl+Alt): C nova, N/P mudar, R nome,\n")
        append("          K teclado, V colar, +/- texto.\n")
    }
}
