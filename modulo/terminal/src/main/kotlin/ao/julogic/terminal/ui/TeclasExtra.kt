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

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import ao.julogic.terminal.R

/**
 * Duas filas de teclas que o teclado do telemóvel não tem. CTRL e ALT valem para a tecla
 * seguinte (toque longo fixa-os); as setas repetem enquanto premidas; deslizar para cima
 * numa tecla com segunda função escreve-a.
 */
class TeclasExtra @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    LinearLayout(context, attrs) {

    var aoEscrever: (String) -> Unit = {}
    var aoPremir: (Int) -> Unit = {}

    private class Tecla(
        val rotulo: String,
        val texto: String? = null,
        val codigo: Int? = null,
        val acima: String? = null,
        val repete: Boolean = false,
    )

    private class Modificador {
        var ativo = false
        var fixo = false
        var vista: TextView? = null
    }

    private val ctrl = Modificador()
    private val alt = Modificador()

    init {
        orientation = VERTICAL
        fila(
            Tecla("ESC", texto = "\u001b"),
            Tecla("/", texto = "/"),
            Tecla("—", texto = "-", acima = "|"),
            Tecla("HOME", codigo = KeyEvent.KEYCODE_MOVE_HOME),
            Tecla("↑", codigo = KeyEvent.KEYCODE_DPAD_UP, repete = true),
            Tecla("END", codigo = KeyEvent.KEYCODE_MOVE_END),
            Tecla("PGUP", codigo = KeyEvent.KEYCODE_PAGE_UP, repete = true),
        )
        fila(
            Tecla("⇥", codigo = KeyEvent.KEYCODE_TAB),
            Tecla(CTRL),
            Tecla(ALT),
            Tecla("←", codigo = KeyEvent.KEYCODE_DPAD_LEFT, repete = true),
            Tecla("↓", codigo = KeyEvent.KEYCODE_DPAD_DOWN, repete = true),
            Tecla("→", codigo = KeyEvent.KEYCODE_DPAD_RIGHT, repete = true),
            Tecla("PGDN", codigo = KeyEvent.KEYCODE_PAGE_DOWN, repete = true),
        )
    }

    /** true se CTRL está ligado; desliga-o se não estiver fixo. */
    fun consumirCtrl() = consumir(ctrl)
    fun consumirAlt() = consumir(alt)

    private fun consumir(m: Modificador): Boolean {
        val estava = m.ativo
        if (estava && !m.fixo) definir(m, false)
        return estava
    }

    private fun definir(m: Modificador, ativo: Boolean, fixo: Boolean = false) {
        m.ativo = ativo
        m.fixo = fixo
        m.vista?.setTextColor(cor(if (ativo) R.color.jlt_destaque else R.color.jlt_tecla))
        m.vista?.paint?.isUnderlineText = fixo
    }

    private fun cor(res: Int) = ContextCompat.getColor(context, res)

    private fun fila(vararg teclas: Tecla) {
        val linha = LinearLayout(context)
        val altura = (42 * resources.displayMetrics.density).toInt()
        addView(linha, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, altura))
        val fundo = TypedValue().also {
            context.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, it, true)
        }.resourceId
        for (t in teclas) {
            val v = TextView(context).apply {
                text = t.rotulo
                gravity = Gravity.CENTER
                textSize = 14f
                setTextColor(cor(R.color.jlt_tecla))
                isClickable = true
                isFocusable = false // não rouba o foco (e o teclado) ao terminal
                if (fundo != 0) setBackgroundResource(fundo)
            }
            linha.addView(v, LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
            ligar(v, t)
        }
    }

    private fun premir(t: Tecla) {
        t.texto?.let(aoEscrever)
        t.codigo?.let(aoPremir)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun ligar(v: TextView, t: Tecla) {
        val modificador = when (t.rotulo) { CTRL -> ctrl; ALT -> alt; else -> null }
        if (modificador != null) {
            modificador.vista = v
            v.setOnClickListener { definir(modificador, !modificador.ativo) }
            v.setOnLongClickListener { definir(modificador, true, fixo = true); true }
            return
        }
        v.setOnClickListener { premir(t) }
        if (!t.repete && t.acima == null) return

        var inicioY = 0f
        var repetiu = false
        val repeticao = object : Runnable {
            override fun run() {
                repetiu = true
                premir(t)
                v.postDelayed(this, 70L)
            }
        }
        v.setOnTouchListener { _: View, e: MotionEvent ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    inicioY = e.y
                    repetiu = false
                    v.isPressed = true
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                    if (t.repete) v.postDelayed(repeticao, 400L)
                }
                MotionEvent.ACTION_UP -> {
                    v.isPressed = false
                    v.removeCallbacks(repeticao)
                    val subiu = inicioY - e.y > v.height / 2
                    if (subiu && t.acima != null) {
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        aoEscrever(t.acima)
                    } else if (!repetiu) {
                        v.performClick()
                    }
                }
                MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    v.removeCallbacks(repeticao)
                }
            }
            true
        }
    }

    private companion object {
        const val CTRL = "CTRL"
        const val ALT = "ALT"
    }
}
