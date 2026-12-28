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
import ao.julogic.terminal.TerminalJulogic
import ao.julogic.terminal.ambiente.Ambiente
import ao.julogic.terminal.servico.ServicoTerminal
import java.io.File
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Registo de todas as sessões abertas. Enquanto houver uma, o [ServicoTerminal] mantém a
 * notificação e o processo vivo em segundo plano. Usar na thread principal.
 */
object GestorSessoes {

    private val sessoes = ArrayList<SessaoTerminal>()
    private val atuais = HashMap<String, SessaoTerminal>()
    private val observadores = CopyOnWriteArraySet<() -> Unit>()

    val total: Int get() = sessoes.size

    fun doGrupo(grupo: String): List<SessaoTerminal> = sessoes.filter { it.grupo == grupo }

    fun temSessoes(grupo: String): Boolean = sessoes.any { it.grupo == grupo }

    /** Sessão escolhida no grupo, se houver alguma. */
    fun atual(grupo: String): SessaoTerminal? =
        atuais[grupo]?.takeIf { it in sessoes } ?: sessoes.lastOrNull { it.grupo == grupo }

    fun escolher(sessao: SessaoTerminal) {
        atuais[sessao.grupo] = sessao
        avisar()
    }

    /** Abre um novo shell e escolhe-o. Devolve null se o limite de sessões foi atingido. */
    fun criar(ctx: Context, grupo: String, pasta: File, comBanner: Boolean, projetos: File?): SessaoTerminal? {
        val config = TerminalJulogic.config
        if (sessoes.size >= config.maxSessoes) return null
        val app = ctx.applicationContext
        pasta.mkdirs()
        val env = AmbienteShell.preparar(app, config, pasta, comBanner, projetos)
        val numero = (doGrupo(grupo).maxOfOrNull { it.numero } ?: 0) + 1
        val shell = if (Ambiente.instalado(app)) "${Ambiente.prefixo(app).path}/bin/login" else config.shell
        val sessao = SessaoTerminal(numero, grupo, pasta, shell, config.linhasHistorico, env, app)
        sessoes.add(sessao)
        ServicoTerminal.sinalizar(app)
        escolher(sessao)
        return sessao
    }

    fun fechar(ctx: Context, sessao: SessaoTerminal) {
        val posicao = doGrupo(sessao.grupo).indexOf(sessao)
        if (!sessoes.remove(sessao)) return
        if (atuais[sessao.grupo] === sessao) {
            val restantes = doGrupo(sessao.grupo)
            val vizinha = restantes.getOrNull((posicao - 1).coerceAtLeast(0))
            if (vizinha != null) atuais[sessao.grupo] = vizinha else atuais.remove(sessao.grupo)
        }
        sessao.desligar()
        // Sem emulador ainda não há processo: sinalizar o PID 0 mataria a própria app
        if (sessao.terminal.emulator != null) sessao.terminal.finishIfRunning()
        atualizarServico(ctx)
        avisar()
    }

    fun encerrarTodas(ctx: Context) {
        sessoes.toList().forEach { fechar(ctx, it) }
    }

    /** `exit`, Ctrl+D ou Ctrl+C fecham logo; com erro, o ecrã fica até se carregar em Enter. */
    internal fun shellTerminou(ctx: Context, sessao: SessaoTerminal) {
        if (sessao !in sessoes) return
        val codigo = sessao.terminal.exitStatus
        if (codigo == 0 || codigo == 130) fechar(ctx, sessao) else avisar()
    }

    internal fun observar(o: () -> Unit) { observadores.add(o) }
    internal fun esquecer(o: () -> Unit) { observadores.remove(o) }
    internal fun avisar() { observadores.forEach { it() } }

    private fun atualizarServico(ctx: Context) {
        if (sessoes.isEmpty()) ServicoTerminal.parar(ctx.applicationContext)
        else ServicoTerminal.sinalizar(ctx.applicationContext)
    }
}
