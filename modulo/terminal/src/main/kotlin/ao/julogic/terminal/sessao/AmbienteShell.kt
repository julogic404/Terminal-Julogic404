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

import android.content.Context
import ao.julogic.terminal.ConfigTerminal
import ao.julogic.terminal.R
import ao.julogic.terminal.ambiente.Ambiente
import java.io.File

/** Prepara o ficheiro de arranque do shell (`ENV`), os textos e as variáveis de ambiente. */
internal object AmbienteShell {

    private val HERDADAS = listOf(
        "ANDROID_ROOT", "ANDROID_DATA", "ANDROID_STORAGE", "ANDROID_ASSETS",
        "ANDROID_I18N_ROOT", "ANDROID_TZDATA_ROOT", "ANDROID_ART_ROOT", "ANDROID_RUNTIME_ROOT",
        "EXTERNAL_STORAGE",
    )
    private val NOME_VALIDO = Regex("[A-Za-z_][A-Za-z0-9_]*")

    fun preparar(ctx: Context, config: ConfigTerminal, pasta: File, comBanner: Boolean, projetos: File?): Map<String, String> {
        val etc = File(ctx.filesDir, "julogic-terminal").apply { mkdirs() }
        val bin = File(ctx.filesDir, "bin").apply { mkdirs() }

        val base = ctx.resources.openRawResource(R.raw.jlt_rc).bufferedReader().use { it.readText() }
        val comandos = config.comandos
            .filter { NOME_VALIDO.matches(it.nome) }
            .joinToString("") { "${it.nome}() { _jl_app ${it.nome}; }\n" }
        val rc = File(etc, "rc.sh").apply { writeText(base + comandos) }
        val nativo = Ambiente.instalado(ctx)
        if (nativo) Ambiente.configurar(ctx)
        val pacotes = if (!nativo) {
            "\nÉ o sh do Android: ls, cd, cp, mv, grep, sed… Não traz gestor de pacotes.\n"
        } else {
            "\n\nPacotes:\n  pkg install <nome>   do repositório próprio\n" +
            "  jl-offline <nome>    reinstalar sem rede\n  jl-oficial           repositório oficial (com PRoot)\n"
        }
        val ajuda = File(etc, "ajuda.txt").apply { writeText(Textos.ajuda(config) + pacotes) }

        val sistema = System.getenv()
        val env = LinkedHashMap<String, String>()
        HERDADAS.forEach { k -> sistema[k]?.let { env[k] = it } }

        // `files/bin` primeiro: scripts do utilizador ali ficam disponíveis em qualquer sítio.
        env["PATH"] = bin.absolutePath + ":" + (sistema["PATH"] ?: "/system/bin:/system/xbin")
        env["HOME"] = pasta.absolutePath
        env["TERM"] = "xterm-256color"
        env["COLORTERM"] = "truecolor"
        env["LANG"] = "en_US.UTF-8"
        env["TMPDIR"] = ctx.cacheDir.absolutePath
        env["JULOGIC_ROOT"] = ctx.filesDir.absolutePath
        if (nativo) {
            env.putAll(Ambiente.variaveis(ctx))
            env["JL_RC"] = rc.absolutePath      // carregado por etc/profile.d (bash)
            env["ENV"] = rc.absolutePath        // se o login cair no sh do Android, mantém o banner
        } else {
            env["ENV"] = rc.absolutePath        // lido pelo shell interativo (mksh)
        }
        env["JL_AJUDA"] = ajuda.absolutePath
        if (projetos != null) env["JL_PROJETOS"] = projetos.absolutePath
        if (comBanner) {
            val grande = File(etc, "banner.txt").apply { writeText(Textos.abertura(config, curto = false)) }
            val curto = File(etc, "banner_curto.txt").apply { writeText(Textos.abertura(config, curto = true)) }
            env["JL_BANNER"] = grande.absolutePath
            env["JL_BANNER_CURTO"] = curto.absolutePath
            env["JL_BANNER_COLUNAS"] = Textos.larguraMinima(config.marca).toString()
        }
        return env
    }
}
