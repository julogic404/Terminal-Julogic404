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

package ao.julogic.terminal.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.Menu
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import ao.julogic.terminal.R
import ao.julogic.terminal.ambiente.Ambiente
import ao.julogic.terminal.TerminalJulogic
import ao.julogic.terminal.sessao.GestorSessoes
import ao.julogic.terminal.sessao.SessaoTerminal
import ao.julogic.terminal.sessao.Textos
import com.termux.terminal.TerminalSession
import com.termux.view.TerminalView
import com.termux.view.TerminalViewClient
import java.io.File

/**
 * Terminal com várias sessões, teclas extra e menu. Ocupa o espaço que o anfitrião lhe der.
 * As sessões sobrevivem ao fecho do ecrã (ver [GestorSessoes]).
 */
class FragmentTerminal : Fragment() {

    private var vista: TerminalView? = null
    private var teclas: TeclasExtra? = null
    private var sessao: SessaoTerminal? = null
    private var tamanhoTexto = 14f
    private var ctrlVolume = false
    private var avisouFim = false
    /** O painel de preparação está visível: o ecrã não pode ser dado como terminado. */
    private var aPreparar = false

    private val observador: () -> Unit = { atualizar() }

    private val grupo: String get() = requireArguments().getString(ARG_GRUPO) ?: "global"

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.jlt_fragment_terminal, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val v = view.findViewById<TerminalView>(R.id.jlt_vista)
        val t = view.findViewById<TeclasExtra>(R.id.jlt_teclas)
        vista = v
        teclas = t
        sessao = null
        avisouFim = false
        aPreparar = false
        tamanhoTexto = preferencias().getFloat(PREF_TAMANHO, 14f)

        v.setTerminalViewClient(clienteVista)
        v.setTextSize(pxDeSp(tamanhoTexto))
        v.setTypeface(Typeface.MONOSPACE)
        v.keepScreenOn = preferencias().getBoolean(PREF_ECRA, false)
        // O gesto que começa no terminal rola o histórico: nunca arrasta o que está à volta
        v.setOnTouchListener { alvo, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN) alvo.parent?.requestDisallowInterceptTouchEvent(true)
            false
        }
        v.setOnCreateContextMenuListener { menu, _, _ -> preencherMenu(menu) }

        t.aoEscrever = { escrever(it) }
        t.aoPremir = { enviarTecla(it) }

        view.findViewById<View>(R.id.jlt_barra).visibility =
            if (requireArguments().getBoolean(ARG_SEPARADORES, true)) View.VISIBLE else View.GONE
        view.findViewById<View>(R.id.jlt_nova).setOnClickListener { novaSessao() }
        view.findViewById<View>(R.id.jlt_menu).setOnClickListener { mostrarMenu(it) }
        configurarCaixaTexto(view)

        GestorSessoes.observar(observador)
        if (GestorSessoes.atual(grupo) == null) novaSessao() else atualizar()
        v.postDelayed({ if (!aPreparar) focar() }, 250)
    }

    override fun onStart() {
        super.onStart()
        atualizar() // as sessões podem ter mudado com o ecrã fora de vista
    }

    override fun onDestroyView() {
        // Só desliga o ecrã: os shells continuam
        GestorSessoes.esquecer(observador)
        sessao?.desligar()
        sessao = null
        vista = null
        teclas = null
        super.onDestroyView()
    }

    // ------------------------------------------------------------------ sessões

    fun novaSessao() {
        if (aPreparar) return
        if (Ambiente.precisaInstalar(requireContext())) {
            preparar()
            return
        }
        val args = requireArguments()
        val pasta = File(args.getString(ARG_PASTA) ?: requireContext().filesDir.absolutePath)
        val criada = GestorSessoes.criar(
            requireContext(), grupo, pasta,
            comBanner = args.getBoolean(ARG_BANNER, false) && !GestorSessoes.temSessoes(grupo),
            projetos = args.getString(ARG_PROJETOS)?.let { File(it) },
        )
        if (criada == null) avisar(getString(R.string.jlt_limite_sessoes))
    }

    // ------------------------------------------------------------------ primeira abertura

    /** Mostra o progresso da preparação e só abre o shell quando o utilizador vir que acabou. */
    private fun preparar() {
        val raiz = view ?: return
        val painel = raiz.findViewById<View>(R.id.jlt_preparacao)
        val titulo = raiz.findViewById<TextView>(R.id.jlt_prep_titulo)
        val barra = raiz.findViewById<ProgressBar>(R.id.jlt_prep_barra)
        val detalhe = raiz.findViewById<TextView>(R.id.jlt_prep_detalhe)
        val botao = raiz.findViewById<Button>(R.id.jlt_prep_botao)
        aPreparar = true
        painel.visibility = View.VISIBLE
        painel.keepScreenOn = true
        botao.visibility = View.GONE
        titulo.setText(R.string.jlt_a_instalar)

        val acompanhar = object : Runnable {
            override fun run() {
                if (view !== raiz || !Ambiente.aInstalar) return
                barra.progress = Ambiente.percentagem
                detalhe.text = getString(R.string.jlt_progresso, Ambiente.percentagem, Ambiente.passo)
                painel.postDelayed(this, 200)
            }
        }
        Ambiente.instalar(requireContext()) { erro ->
            if (view !== raiz) return@instalar
            painel.keepScreenOn = false
            if (erro == null) {
                barra.progress = 100
                titulo.setText(R.string.jlt_pronto)
                detalhe.setText(R.string.jlt_pronto_detalhe)
                botao.setText(R.string.jlt_abrir_terminal)
            } else {
                titulo.setText(R.string.jlt_prep_falhou)
                detalhe.text = getString(R.string.jlt_instalacao_falhou, erro)
                botao.setText(R.string.jlt_usar_shell)
            }
            botao.visibility = View.VISIBLE
            botao.setOnClickListener {
                aPreparar = false
                painel.visibility = View.GONE
                if (!GestorSessoes.temSessoes(grupo)) novaSessao()
                atualizar()
                focar()
            }
        }
        painel.post(acompanhar)
    }

    /** Liga o ecrã à sessão escolhida e redesenha os separadores. */
    private fun atualizar() {
        val v = vista ?: return
        val escolhida = GestorSessoes.atual(grupo)
        if (escolhida == null) {
            if (!aPreparar && !avisouFim && !isStateSaved) {
                avisouFim = true
                v.post { if (isAdded) anfitriao()?.terminalTerminou() }
            }
            return
        }
        avisouFim = false
        if (escolhida !== sessao) {
            sessao?.desligar()
            sessao = escolhida
            escolhida.vista = v
            escolhida.aoComando = { anfitriao()?.terminalComando(it) }
            v.attachSession(escolhida.terminal)
            v.onScreenUpdated()
        }
        desenharSeparadores()
    }

    private fun desenharSeparadores() {
        val contentor = view?.findViewById<LinearLayout>(R.id.jlt_separadores) ?: return
        contentor.removeAllViews()
        val margem = (12 * resources.displayMetrics.density).toInt()
        for (s in GestorSessoes.doGrupo(grupo)) {
            val separador = TextView(requireContext()).apply {
                text = s.rotulo
                gravity = Gravity.CENTER
                textSize = 13f
                setPadding(margem, 0, margem, 0)
                setTextColor(cor(corDaSessao(s, s === sessao)))
                if (s === sessao) setBackgroundResource(R.drawable.jlt_separador_ativo)
                setOnClickListener { GestorSessoes.escolher(s); focar() }
                setOnLongClickListener { renomear(s); true }
            }
            contentor.addView(separador, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
    }

    internal fun corDaSessao(s: SessaoTerminal, escolhida: Boolean): Int = when {
        !s.ativa -> R.color.jlt_erro
        escolhida -> R.color.jlt_destaque
        else -> R.color.jlt_texto_suave
    }

    fun renomear(s: SessaoTerminal) {
        val campo = EditText(requireContext()).apply {
            setText(s.rotulo)
            setSingleLine()
            selectAll()
        }
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.jlt_renomear)
            .setView(campo)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                s.nome = campo.text.toString().trim().ifEmpty { null }
                GestorSessoes.avisar()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun mudarSessao(passo: Int) {
        val todas = GestorSessoes.doGrupo(grupo)
        if (todas.size < 2) return
        GestorSessoes.escolher(todas[(todas.indexOf(sessao) + passo + todas.size) % todas.size])
    }

    // ------------------------------------------------------------------ entrada

    private fun escrever(texto: String) {
        val s = sessao ?: return
        // CTRL/ALT da barra também valem para as teclas escritas por ela
        val alt = teclas?.consumirAlt() == true
        val ctrl = teclas?.consumirCtrl() == true
        var saida = texto
        if (ctrl && texto.length == 1) {
            val c = texto[0].uppercaseChar()
            if (c == '/') saida = "\u001f" else if (c.code in 64..95) saida = (c.code - 64).toChar().toString()
        }
        s.terminal.write(if (alt) "\u001b$saida" else saida)
    }

    private fun enviarTecla(codigo: Int) {
        val v = vista ?: return
        val t = SystemClock.uptimeMillis()
        v.dispatchKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, codigo, 0))
        v.dispatchKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, codigo, 0))
    }

    private fun focar() {
        val v = vista ?: return
        v.requestFocus()
        teclado()?.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT)
    }

    fun alternarTeclado() {
        val v = vista ?: return
        val visivel = ViewCompat.getRootWindowInsets(v)?.isVisible(WindowInsetsCompat.Type.ime()) == true
        if (visivel) teclado()?.hideSoftInputFromWindow(v.windowToken, 0) else focar()
    }

    private fun teclado() = context?.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager

    /** Caixa para escrever comandos com o teclado normal (correção, ditado, colar). */
    private fun configurarCaixaTexto(raiz: View) {
        val campo = raiz.findViewById<EditText>(R.id.jlt_texto)
        campo.setOnEditorActionListener { _, acao, e ->
            val enter = e != null && e.keyCode == KeyEvent.KEYCODE_ENTER && e.action == KeyEvent.ACTION_DOWN
            if (acao == EditorInfo.IME_ACTION_SEND || enter) {
                sessao?.terminal?.write(campo.text.toString() + "\r")
                campo.setText("")
                true
            } else {
                false
            }
        }
    }

    private fun alternarCaixaTexto() {
        val campo = view?.findViewById<EditText>(R.id.jlt_texto) ?: return
        if (campo.visibility == View.VISIBLE) {
            campo.visibility = View.GONE
            focar()
        } else {
            campo.visibility = View.VISIBLE
            campo.requestFocus()
            teclado()?.showSoftInput(campo, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    // ------------------------------------------------------------------ menu

    fun mostrarMenu(ancora: View) {
        PopupMenu(requireContext(), ancora).apply {
            preencherMenu(menu)
            show()
        }
    }

    private fun preencherMenu(menu: Menu) {
        fun item(texto: Int, acao: () -> Unit) {
            menu.add(texto).setOnMenuItemClickListener { acao(); true }
        }
        item(R.string.jlt_colar) { sessao?.colar() }
        item(R.string.jlt_escolher_url) { escolherUrl() }
        item(R.string.jlt_partilhar) { partilhar() }
        item(R.string.jlt_caixa_texto) { alternarCaixaTexto() }
        item(R.string.jlt_renomear) { sessao?.let { renomear(it) } }
        item(R.string.jlt_reiniciar) { sessao?.terminal?.reset(); vista?.onScreenUpdated() }
        item(R.string.jlt_fechar_sessao) { confirmarFecho() }
        item(R.string.jlt_ecra_ligado) { alternarEcraLigado() }
        item(R.string.jlt_ajuda) { ajuda() }
    }

    private fun confirmarFecho() {
        val s = sessao ?: return
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.jlt_fechar_sessao)
            .setMessage(R.string.jlt_fechar_pergunta)
            .setPositiveButton(android.R.string.ok) { _, _ -> context?.let { GestorSessoes.fechar(it, s) } }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun escolherUrl() {
        val urls = URL.findAll(sessao?.transcricao().orEmpty()).map { it.value.trimEnd('.', ',', ')') }
            .distinct().toList().asReversed().toTypedArray()
        if (urls.isEmpty()) return avisar(getString(R.string.jlt_sem_urls))
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.jlt_escolher_url)
            .setItems(urls) { _, i -> abrirUrl(urls[i]) }
            .show()
    }

    private fun abrirUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            val cm = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("url", url))
            avisar(getString(R.string.jlt_copiado))
        }
    }

    private fun partilhar() {
        val texto = sessao?.transcricao().orEmpty()
        if (texto.isEmpty()) return
        // Só o fim: um Intent não aguenta um histórico enorme
        val envio = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, texto.takeLast(100_000))
        startActivity(Intent.createChooser(envio, getString(R.string.jlt_partilhar)))
    }

    private fun alternarEcraLigado() {
        val ligado = !preferencias().getBoolean(PREF_ECRA, false)
        preferencias().edit().putBoolean(PREF_ECRA, ligado).apply()
        vista?.keepScreenOn = ligado
        avisar(getString(if (ligado) R.string.jlt_ecra_ligado_sim else R.string.jlt_ecra_ligado_nao))
    }

    private fun ajuda() {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.jlt_ajuda)
            .setMessage(Textos.ajuda(TerminalJulogic.config))
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    // ------------------------------------------------------------------ helpers

    private fun anfitriao(): AnfitriaoTerminal? =
        parentFragment as? AnfitriaoTerminal ?: activity as? AnfitriaoTerminal

    private fun preferencias() = requireContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun pxDeSp(sp: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, resources.displayMetrics).toInt()

    private fun cor(res: Int) = ContextCompat.getColor(requireContext(), res)

    private fun avisar(texto: String) {
        context?.let { Toast.makeText(it, texto, Toast.LENGTH_SHORT).show() }
    }

    private fun mudarTamanho(passo: Float) {
        tamanhoTexto = (tamanhoTexto + passo).coerceIn(8f, 30f)
        vista?.setTextSize(pxDeSp(tamanhoTexto))
        preferencias().edit().putFloat(PREF_TAMANHO, tamanhoTexto).apply()
    }

    private fun fecharSeTerminada(s: TerminalSession?): Boolean {
        val atual = sessao ?: return false
        if (s == null || s.isRunning) return false
        context?.let { GestorSessoes.fechar(it, atual) }
        return true
    }

    private fun atalho(e: KeyEvent): Boolean {
        val letra = e.getUnicodeChar(0).toChar()
        when {
            letra == 'c' -> novaSessao()
            letra == 'n' -> mudarSessao(1)
            letra == 'p' -> mudarSessao(-1)
            letra == 'r' -> sessao?.let { renomear(it) }
            letra == 'k' -> alternarTeclado()
            letra == 'v' -> sessao?.colar()
            letra == '+' || letra == '=' -> mudarTamanho(1f)
            letra == '-' -> mudarTamanho(-1f)
            else -> return false
        }
        return true
    }

    private fun deTecladoCompleto(e: KeyEvent?) =
        e?.device?.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC

    // ------------------------------------------------------------------ cliente da view

    private val clienteVista = object : TerminalViewClient {
        override fun onScale(scale: Float): Float {
            if (scale < 0.9f || scale > 1.1f) {
                mudarTamanho(if (scale > 1f) 1f else -1f)
                return 1.0f
            }
            return scale
        }

        override fun onSingleTapUp(e: MotionEvent?) { focar() }
        override fun shouldBackButtonBeMappedToEscape(): Boolean = false
        override fun shouldEnforceCharBasedInput(): Boolean = true
        override fun shouldUseCtrlSpaceWorkaround(): Boolean = false
        override fun isTerminalViewSelected(): Boolean = true
        override fun copyModeChanged(copyMode: Boolean) {}

        override fun onKeyDown(keyCode: Int, e: KeyEvent?, session: TerminalSession?): Boolean {
            if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN && !deTecladoCompleto(e)) {
                ctrlVolume = true
                return true
            }
            if (keyCode == KeyEvent.KEYCODE_ENTER && fecharSeTerminada(session)) return true
            return e != null && e.isCtrlPressed && e.isAltPressed && atalho(e)
        }

        override fun onKeyUp(keyCode: Int, e: KeyEvent?): Boolean {
            if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN && !deTecladoCompleto(e)) {
                ctrlVolume = false
                return true
            }
            return false
        }

        override fun onLongPress(event: MotionEvent?): Boolean = false
        override fun readControlKey(): Boolean = teclas?.consumirCtrl() == true || ctrlVolume
        override fun readAltKey(): Boolean = teclas?.consumirAlt() == true
        override fun readShiftKey(): Boolean = false
        override fun readFnKey(): Boolean = false

        override fun onCodePoint(codePoint: Int, ctrlDown: Boolean, session: TerminalSession?): Boolean =
            (codePoint == 10 || codePoint == 13) && fecharSeTerminada(session)

        override fun onEmulatorSet() {}

        override fun logError(tag: String?, message: String?) { Log.e(tag ?: TAG, message.orEmpty()) }
        override fun logWarn(tag: String?, message: String?) { Log.w(tag ?: TAG, message.orEmpty()) }
        override fun logInfo(tag: String?, message: String?) { Log.i(tag ?: TAG, message.orEmpty()) }
        override fun logDebug(tag: String?, message: String?) { Log.d(tag ?: TAG, message.orEmpty()) }
        override fun logVerbose(tag: String?, message: String?) { Log.v(tag ?: TAG, message.orEmpty()) }
        override fun logStackTraceWithMessage(tag: String?, message: String?, e: Exception?) {
            Log.e(tag ?: TAG, message.orEmpty(), e)
        }
        override fun logStackTrace(tag: String?, e: Exception?) { Log.e(tag ?: TAG, "erro", e) }
    }

    companion object {
        private const val TAG = "FragmentTerminal"
        private const val ARG_GRUPO = "grupo"
        private const val ARG_PASTA = "pasta"
        private const val ARG_BANNER = "banner"
        private const val ARG_PROJETOS = "projetos"
        private const val ARG_SEPARADORES = "separadores"
        private const val PREFS = "julogic_terminal"
        private const val PREF_TAMANHO = "tamanho_texto"
        private const val PREF_ECRA = "ecra_ligado"
        private val URL = Regex("""https?://[^\s"'<>`]+""")

        /**
         * @param grupo      sessões que aparecem juntas (ex.: uma chave por projeto).
         * @param pasta      pasta inicial dos shells.
         * @param comBanner  mostra o banner na primeira sessão do grupo.
         * @param projetos   destino do comando `projetos`, se acessível.
         * @param separadores mostra a barra de sessões (desligar se o anfitrião tiver a sua).
         */
        fun criar(
            grupo: String,
            pasta: File,
            comBanner: Boolean = false,
            projetos: File? = null,
            separadores: Boolean = true,
        ) = FragmentTerminal().apply {
            arguments = Bundle().apply {
                putString(ARG_GRUPO, grupo)
                putString(ARG_PASTA, pasta.absolutePath)
                putBoolean(ARG_BANNER, comBanner)
                putBoolean(ARG_SEPARADORES, separadores)
                projetos?.let { putString(ARG_PROJETOS, it.absolutePath) }
            }
        }
    }
}
