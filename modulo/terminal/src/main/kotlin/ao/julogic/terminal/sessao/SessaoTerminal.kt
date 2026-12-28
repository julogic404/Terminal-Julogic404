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

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.util.Log
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient
import com.termux.view.TerminalView
import java.io.File

/**
 * Sessão com pseudo-terminal real, que continua viva com o ecrã fechado.
 * Criar e fechar através de [GestorSessoes].
 */
class SessaoTerminal internal constructor(
    val numero: Int,
    /** Sessões do mesmo grupo aparecem juntas (ex.: uma por projeto). */
    val grupo: String,
    pasta: File,
    shell: String,
    linhasHistorico: Int,
    ambiente: Map<String, String>,
    private val ctx: Context,
) : TerminalSessionClient {

    val terminal = TerminalSession(
        shell,
        pasta.absolutePath,
        arrayOf(shell.substringAfterLast('/')),
        ambiente.map { "${it.key}=${it.value}" }.toTypedArray(),
        linhasHistorico,
        this,
    )

    /** Nome dado pelo utilizador. */
    var nome: String? = null

    val rotulo: String get() = nome ?: "Sessão $numero"
    val ativa: Boolean get() = terminal.isRunning

    /** Título definido pelo programa que corre no shell. */
    val titulo: String? get() = terminal.title?.takeIf { it.isNotBlank() && !it.startsWith(PREFIXO_APP) }

    internal var vista: TerminalView? = null
    internal var aoComando: ((String) -> Unit)? = null

    /** Todo o texto do terminal, incluindo o histórico. */
    fun transcricao(): String = terminal.emulator?.screen?.transcriptText?.trim().orEmpty()

    fun colar() {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val texto = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString()
        if (!texto.isNullOrEmpty()) terminal.emulator?.paste(texto)
    }

    internal fun desligar() {
        vista = null
        aoComando = null
    }

    // ----------------------------------------------------------------- TerminalSessionClient

    override fun onTextChanged(changedSession: TerminalSession) { vista?.onScreenUpdated() }

    override fun onTitleChanged(changedSession: TerminalSession) {
        val t = changedSession.title.orEmpty()
        if (t.startsWith(PREFIXO_APP)) aoComando?.invoke(t.removePrefix(PREFIXO_APP))
        else GestorSessoes.avisar()
    }

    override fun onSessionFinished(finishedSession: TerminalSession) {
        vista?.onScreenUpdated()
        GestorSessoes.shellTerminou(ctx, this)
    }

    override fun onCopyTextToClipboard(session: TerminalSession, text: String?) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("terminal", text.orEmpty()))
    }

    override fun onPasteTextFromClipboard(session: TerminalSession?) = colar()
    override fun onBell(session: TerminalSession) {}
    override fun onColorsChanged(session: TerminalSession) { vista?.onScreenUpdated() }
    override fun onTerminalCursorStateChange(state: Boolean) {}
    override fun getTerminalCursorStyle(): Int? = null

    override fun logError(tag: String?, message: String?) { Log.e(tag ?: TAG, message.orEmpty()) }
    override fun logWarn(tag: String?, message: String?) { Log.w(tag ?: TAG, message.orEmpty()) }
    override fun logInfo(tag: String?, message: String?) { Log.i(tag ?: TAG, message.orEmpty()) }
    override fun logDebug(tag: String?, message: String?) { Log.d(tag ?: TAG, message.orEmpty()) }
    override fun logVerbose(tag: String?, message: String?) { Log.v(tag ?: TAG, message.orEmpty()) }
    override fun logStackTraceWithMessage(tag: String?, message: String?, e: Exception?) {
        Log.e(tag ?: TAG, message.orEmpty(), e)
    }
    override fun logStackTrace(tag: String?, e: Exception?) { Log.e(tag ?: TAG, "erro", e) }

    private companion object {
        const val TAG = "SessaoTerminal"
        const val PREFIXO_APP = "julogic:"
    }
}
