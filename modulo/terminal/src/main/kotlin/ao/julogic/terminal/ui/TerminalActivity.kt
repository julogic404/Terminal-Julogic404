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
