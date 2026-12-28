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

import android.graphics.Paint
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import ao.julogic.terminal.R
import ao.julogic.terminal.sessao.GestorSessoes
import java.io.File

/**
 * Terminal em ecrã inteiro, com gaveta de sessões. Voltar não termina as sessões: continuam
 * em segundo plano até `exit` ou "Sair" na notificação.
 */
class FragmentTerminalEcra : Fragment(), AnfitriaoTerminal {

    private val observador: () -> Unit = { desenharSessoes() }
    private val grupo: String get() = requireArguments().getString(ARG_GRUPO) ?: "global"

    private val terminal: FragmentTerminal?
        get() = childFragmentManager.findFragmentById(R.id.jlt_conteudo) as? FragmentTerminal

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.jlt_fragment_ecra, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val gaveta = view.findViewById<DrawerLayout>(R.id.jlt_gaveta)
        view.findViewById<View>(R.id.jlt_voltar).setOnClickListener { voltar() }
        view.findViewById<View>(R.id.jlt_abrir_gaveta).setOnClickListener { gaveta.openDrawer(Gravity.START) }
        view.findViewById<View>(R.id.jlt_ecra_menu).setOnClickListener { terminal?.mostrarMenu(it) }
        view.findViewById<View>(R.id.jlt_gaveta_teclado).setOnClickListener {
            gaveta.closeDrawers()
            terminal?.alternarTeclado()
        }
        view.findViewById<View>(R.id.jlt_gaveta_nova).setOnClickListener {
            gaveta.closeDrawers()
            terminal?.novaSessao()
        }

        // Voltar fecha primeiro a gaveta
        val fecharGaveta = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() = gaveta.closeDrawers()
        }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, fecharGaveta)
        gaveta.addDrawerListener(object : DrawerLayout.SimpleDrawerListener() {
            override fun onDrawerOpened(drawerView: View) { fecharGaveta.isEnabled = true }
            override fun onDrawerClosed(drawerView: View) { fecharGaveta.isEnabled = false }
        })

        if (savedInstanceState == null) {
            val a = requireArguments()
            childFragmentManager.beginTransaction()
                .replace(
                    R.id.jlt_conteudo,
                    FragmentTerminal.criar(
                        grupo = grupo,
                        pasta = File(a.getString(ARG_PASTA) ?: requireContext().filesDir.absolutePath),
                        comBanner = a.getBoolean(ARG_BANNER, true),
                        projetos = a.getString(ARG_PROJETOS)?.let { File(it) },
                        separadores = false,
                    ),
                )
                .commit()
        }
        GestorSessoes.observar(observador)
        desenharSessoes()
    }

    override fun onDestroyView() {
        GestorSessoes.esquecer(observador)
        super.onDestroyView()
    }

    private fun desenharSessoes() {
        val raiz = view ?: return
        val lista = raiz.findViewById<LinearLayout>(R.id.jlt_lista_sessoes)
        val atual = GestorSessoes.atual(grupo)
        raiz.findViewById<TextView>(R.id.jlt_titulo).text = atual?.rotulo ?: getString(R.string.jlt_titulo)
        lista.removeAllViews()
        val margem = (14 * resources.displayMetrics.density).toInt()
        GestorSessoes.doGrupo(grupo).forEachIndexed { i, s ->
            val linha = TextView(requireContext()).apply {
                text = listOfNotNull("[${i + 1}] ${s.rotulo}", s.titulo).joinToString("\n")
                textSize = 14f
                setPadding(margem, margem, margem, margem)
                val cor = when {
                    !s.ativa -> R.color.jlt_erro
                    s === atual -> R.color.jlt_destaque
                    else -> R.color.jlt_tecla
                }
                setTextColor(ContextCompat.getColor(context, cor))
                if (!s.ativa) paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                if (s === atual) setBackgroundResource(R.drawable.jlt_separador_ativo)
                setOnClickListener {
                    GestorSessoes.escolher(s)
                    raiz.findViewById<DrawerLayout>(R.id.jlt_gaveta).closeDrawers()
                }
                setOnLongClickListener { terminal?.renomear(s); true }
            }
            lista.addView(linha, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
    }

    private fun voltar() {
        if (isAdded && !parentFragmentManager.isStateSaved) parentFragmentManager.popBackStack()
    }

    override fun terminalTerminou() = voltar()

    override fun terminalComando(comando: String) {
        // Sem projeto aberto, os comandos da app não têm efeito
    }

    companion object {
        private const val ARG_GRUPO = "grupo"
        private const val ARG_PASTA = "pasta"
        private const val ARG_BANNER = "banner"
        private const val ARG_PROJETOS = "projetos"

        fun criar(grupo: String, pasta: File, comBanner: Boolean = true, projetos: File? = null) =
            FragmentTerminalEcra().apply {
                arguments = Bundle().apply {
                    putString(ARG_GRUPO, grupo)
                    putString(ARG_PASTA, pasta.absolutePath)
                    putBoolean(ARG_BANNER, comBanner)
                    projetos?.let { putString(ARG_PROJETOS, it.absolutePath) }
                }
            }
    }
}
