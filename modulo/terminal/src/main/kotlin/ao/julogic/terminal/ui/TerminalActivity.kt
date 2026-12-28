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

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import ao.julogic.terminal.R
import ao.julogic.terminal.TerminalJulogic

/** Ecrã pronto a usar: `startActivity(Intent(this, TerminalActivity::class.java))`. */
class TerminalActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!TerminalJulogic.disponivel) {
            Toast.makeText(this, R.string.jlt_requer_android7, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        // O ecrã do terminal sai com popBackStack; sem entradas, fecha a atividade
        supportFragmentManager.addOnBackStackChangedListener {
            if (supportFragmentManager.backStackEntryCount == 0) finish()
        }
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .add(android.R.id.content, FragmentTerminalEcra.criar(grupo = "global", pasta = filesDir))
                .addToBackStack(null)
                .commit()
        }
    }
}
