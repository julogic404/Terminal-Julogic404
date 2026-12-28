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

package ao.julogic.terminal.servico

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import ao.julogic.terminal.R
import ao.julogic.terminal.TerminalJulogic
import ao.julogic.terminal.sessao.GestorSessoes

/**
 * Serviço em primeiro plano das sessões de terminal. Mostra a notificação
 * “julogic404 · N sessões” com as ações **Sair** e **Adquirir/Libertar wakelock**.
 */
class ServicoTerminal : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACAO_SAIR -> {
                GestorSessoes.encerrarTodas(this)
                stopSelf()
                return START_NOT_STICKY
            }
            ACAO_WAKELOCK -> alternarWakeLock()
        }
        val tipo = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        // Cumpre sempre a promessa de startForegroundService(), mesmo quando a ordem é “parar”.
        ServiceCompat.startForeground(this, ID, construir(this), tipo)
        if (intent?.action == ACAO_PARAR && GestorSessoes.total == 0) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    private fun alternarWakeLock() {
        val atual = wakeLock
        if (atual?.isHeld == true) {
            atual.release(); wakeLock = null
        } else {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "julogic:terminal").apply {
                setReferenceCounted(false); acquire()
            }
        }
        wakelockAtivo = wakeLock?.isHeld == true
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(ID, construir(this))
    }

    override fun onDestroy() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        wakeLock = null
        wakelockAtivo = false
        super.onDestroy()
    }

    companion object {
        private const val ID = 4043
        private const val CANAL = "terminal"
        const val ACAO_SAIR = "ao.julogic.terminal.SAIR"
        const val ACAO_WAKELOCK = "ao.julogic.terminal.WAKELOCK"
        const val ACAO_ATUALIZAR = "ao.julogic.terminal.ATUALIZAR"
        private const val ACAO_PARAR = "ao.julogic.terminal.PARAR"

        @Volatile var wakelockAtivo = false
            private set

        /** Cria/atualiza a notificação (inicia o serviço se ainda não estiver a correr). */
        fun sinalizar(ctx: Context) {
            iniciarSeguro(ctx, ACAO_ATUALIZAR)
        }

        /** Ordem de paragem ao próprio serviço (sem a corrida de `stopService`). */
        fun parar(ctx: Context) {
            iniciarSeguro(ctx, ACAO_PARAR)
        }

        /** Android 12+ pode recusar iniciar um serviço em 1.º plano a partir do 2.º plano: não deve crashar. */
        private fun iniciarSeguro(ctx: Context, acao: String) {
            runCatching {
                ContextCompat.startForegroundService(ctx, Intent(ctx, ServicoTerminal::class.java).setAction(acao))
            }.onFailure { android.util.Log.w("ServicoTerminal", "Não foi possível iniciar o serviço ($acao): ${it.message}") }
        }

        private fun criarCanal(ctx: Context) {
            if (Build.VERSION.SDK_INT < 26) return
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CANAL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CANAL, "Sessões do terminal", NotificationManager.IMPORTANCE_LOW).apply {
                        description = "Mantém o terminal ativo em segundo plano"
                        setShowBadge(false)
                    },
                )
            }
        }

        private fun acao(ctx: Context, codigo: Int, acao: String): PendingIntent =
            PendingIntent.getService(
                ctx, codigo, Intent(ctx, ServicoTerminal::class.java).setAction(acao),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        private fun abrirApp(ctx: Context): PendingIntent? {
            val i = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP) ?: return null
            return PendingIntent.getActivity(ctx, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

        fun construir(ctx: Context): Notification {
            criarCanal(ctx)
            val n = GestorSessoes.total
            val texto = if (n == 1) "1 sessão" else "$n sessões"
            return NotificationCompat.Builder(ctx, CANAL)
                .setSmallIcon(R.drawable.jlt_ic_notificacao)
                .setContentTitle(TerminalJulogic.config.nome)
                .setContentText(texto)
                .setColor(ContextCompat.getColor(ctx, R.color.jlt_notificacao))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(true)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(abrirApp(ctx))
                .addAction(0, "Sair", acao(ctx, 1, ACAO_SAIR))
                .addAction(
                    0,
                    if (wakelockAtivo) "Libertar wakelock" else "Adquirir wakelock",
                    acao(ctx, 2, ACAO_WAKELOCK),
                )
                .build()
        }
    }
}
