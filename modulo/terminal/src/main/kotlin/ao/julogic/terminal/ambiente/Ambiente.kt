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

package ao.julogic.terminal.ambiente

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.system.Os
import android.util.Log
import ao.julogic.terminal.R
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Ambiente nativo (prefixo `usr` com bash, apt e pkg), sem distribuição Linux nem PRoot.
 * Os binários são compilados para o caminho desta app: ver o workflow `build-terminal.yml`, no repositório julogic-terminal.
 */
internal object Ambiente {

    private const val TAG = "Ambiente"
    private const val PREFIXO_TERMUX = "/data/data/com.termux/"
    private val principal = Handler(Looper.getMainLooper())
    private val pendentes = ArrayList<(String?) -> Unit>()

    /** Se a instalação falhar, não se insiste até a app reiniciar. */
    var falhou = false
        private set

    /** Progresso da instalação em curso (0–100) e o último ficheiro extraído. */
    @Volatile var percentagem = 0
        private set
    @Volatile var passo = ""
        private set

    val aInstalar get() = pendentes.isNotEmpty()

    // O caminho tem de ser /data/data/<pacote> (o compilado), e não /data/user/0/<pacote>.
    fun dados(ctx: Context) = "/data/data/${ctx.packageName}"
    fun ficheiros(ctx: Context) = File(dados(ctx), "files")
    fun prefixo(ctx: Context) = File(ficheiros(ctx), "usr")
    fun casa(ctx: Context) = File(ficheiros(ctx), "home")

    fun instalado(ctx: Context) = File(prefixo(ctx), "bin/login").exists()

    fun precisaInstalar(ctx: Context) =
        !instalado(ctx) && !falhou && compativel(ctx) && Bootstrap.incluido

    /** O bootstrap só serve para o pacote para o qual foi compilado. */
    private fun compativel(ctx: Context): Boolean =
        lerAsset(ctx, "pacote.txt").let { it == null || it == ctx.packageName }

    private fun lerAsset(ctx: Context, nome: String): String? = try {
        ctx.assets.open("julogic-terminal/$nome").bufferedReader().use { it.readText().trim() }
    } catch (e: Exception) {
        null
    }

    /** [aoTerminar] corre na thread principal; recebe null em caso de sucesso. Chamar também nela. */
    fun instalar(ctx: Context, aoTerminar: (String?) -> Unit) {
        val app = ctx.applicationContext
        pendentes.add(aoTerminar)
        if (pendentes.size > 1) return // já há uma instalação a correr
        percentagem = 0
        passo = ""
        Thread {
            val erro = try {
                extrair(app)
                null
            } catch (e: Throwable) {
                Log.e(TAG, "instalação do ambiente", e)
                e.message ?: e.javaClass.simpleName
            }
            principal.post {
                falhou = erro != null
                val avisar = pendentes.toList()
                pendentes.clear()
                avisar.forEach { it(erro) }
            }
        }.start()
    }

    private fun extrair(ctx: Context) {
        val temporario = File(ficheiros(ctx), "usr-instalacao")
        apagar(temporario)
        check(temporario.mkdirs()) { "não foi possível criar ${temporario.path}" }
        val raiz = temporario.canonicalPath + File.separator
        val ligacoes = ArrayList<Pair<String, File>>()

        fun destino(nome: String): File {
            val f = File(temporario, nome)
            val pai = checkNotNull(f.parentFile)
            pai.mkdirs()
            check((pai.canonicalPath + File.separator).startsWith(raiz)) { "entrada inválida: $nome" }
            return f
        }

        val origem = Bootstrap.abrir()
        val total = origem.available().coerceAtLeast(1)
        fun medir() {
            percentagem = ((total - origem.available()) * 100L / total).toInt().coerceIn(0, 99)
        }
        val bloco = ByteArray(64 * 1024)
        ZipInputStream(origem).use { zip ->
            while (true) {
                val entrada = zip.nextEntry ?: break
                val nome = entrada.name
                passo = nome
                medir()
                if (nome == "SYMLINKS.txt") {
                    zip.readBytes().toString(Charsets.UTF_8).lineSequence()
                        .filter { it.isNotBlank() }
                        .forEach { linha ->
                            val partes = linha.split("←")
                            check(partes.size == 2) { "ligação inválida: $linha" }
                            ligacoes.add(partes[0] to destino(partes[1]))
                        }
                } else if (entrada.isDirectory) {
                    destino(nome).mkdirs()
                } else {
                    val f = destino(nome)
                    f.outputStream().use { saida ->
                        while (true) {
                            val n = zip.read(bloco)
                            if (n < 0) break
                            saida.write(bloco, 0, n)
                            medir()
                        }
                    }
                    if (nome.startsWith("bin/") || nome.startsWith("libexec") || nome.startsWith("lib/apt/")) {
                        Os.chmod(f.path, 448) // 0700
                    }
                }
            }
        }
        passo = "a criar ligações e a ativar o ambiente"
        check(ligacoes.isNotEmpty()) { "bootstrap incompleto (sem SYMLINKS.txt)" }
        ligacoes.forEach { (alvo, ligacao) -> Os.symlink(alvo, ligacao.path) }

        val prefixo = prefixo(ctx)
        apagar(prefixo)
        check(temporario.renameTo(prefixo)) { "não foi possível ativar o ambiente" }
        casa(ctx).mkdirs()
        File(prefixo, "tmp").mkdirs()
        File(prefixo, "etc/motd").writeText("") // o texto original fala do Termux
        corrigirCaminhos(ctx)
    }

    /**
     * Alguns scripts do bootstrap (login, pkg…) podem vir com o caminho do Termux. Sem isto o
     * login cai no shell do Android, sem banner nem cores, e o pkg dá «Permission denied».
     * Corrige uma vez, também em instalações já existentes.
     */
    private fun corrigirCaminhos(ctx: Context) {
        val prefixo = prefixo(ctx)
        val marca = File(prefixo, "etc/julogic-caminhos")
        if (marca.exists()) return
        val certo = "${dados(ctx)}/"
        if (certo != PREFIXO_TERMUX) {
            listOf("bin", "etc", "libexec", "var/lib/dpkg/info").forEach { corrigirPasta(File(prefixo, it), certo) }
        }
        marca.parentFile?.mkdirs()
        marca.writeText("1\n")
    }

    /** Só ficheiros de texto; não segue ligações. Reescrever mantém as permissões. */
    private fun corrigirPasta(f: File, certo: String) {
        val ligacao = try {
            Os.readlink(f.path); true
        } catch (e: Exception) {
            false
        }
        if (ligacao) return
        if (f.isDirectory) {
            f.listFiles()?.forEach { corrigirPasta(it, certo) }
            return
        }
        if (!f.isFile || f.length() > 512 * 1024) return
        try {
            val bytes = f.readBytes()
            if (bytes.any { it == 0.toByte() }) return // binário
            val texto = String(bytes, Charsets.ISO_8859_1) // byte a byte: não altera o resto
            if (PREFIXO_TERMUX in texto) {
                f.writeBytes(texto.replace(PREFIXO_TERMUX, certo).toByteArray(Charsets.ISO_8859_1))
            }
        } catch (e: Exception) {
            Log.w(TAG, "não corrigi ${f.path}", e)
        }
    }

    /** Apaga sem seguir ligações simbólicas. */
    private fun apagar(f: File) {
        val ligacao = try {
            Os.readlink(f.path); true
        } catch (e: Exception) {
            false
        }
        if (!ligacao) f.listFiles()?.forEach { apagar(it) }
        f.delete()
    }

    /** Repositório próprio, cache e comandos extra. Repetido a cada sessão: é barato. */
    fun configurar(ctx: Context) {
        val prefixo = prefixo(ctx)
        corrigirCaminhos(ctx)

        val url = lerAsset(ctx, "repositorio.txt").orEmpty()
        val lista = File(prefixo, "etc/apt/sources.list")
        if (url.startsWith("https://")) {
            val texto = "# Repositório próprio (escrito pela app)\ndeb [trusted=yes] $url stable main\n"
            if (!lista.exists() || lista.readText() != texto) lista.writeText(texto)
        }

        // Guarda os .deb descarregados, para reinstalar sem rede
        val conf = File(prefixo, "etc/apt/apt.conf.d").apply { mkdirs() }
        File(conf, "99julogic").writeText(
            "APT::Keep-Downloaded-Packages \"true\";\nBinary::apt::APT::Keep-Downloaded-Packages \"true\";\n",
        )

        File(prefixo, "etc/profile.d").mkdirs()
        File(prefixo, "etc/profile.d/zz-julogic.sh").writeText("[ -n \"\$JL_RC\" ] && . \"\$JL_RC\"\n")

        comando(ctx, "jl-offline", R.raw.jlt_offline)
        comando(ctx, "jl-oficial", R.raw.jlt_oficial)
    }

    private fun comando(ctx: Context, nome: String, recurso: Int) {
        val prefixo = prefixo(ctx)
        val texto = ctx.resources.openRawResource(recurso).bufferedReader().use { it.readText() }
        val f = File(prefixo, "bin/$nome")
        f.writeText("#!${prefixo.path}/bin/bash\n$texto")
        Os.chmod(f.path, 448)
    }

    fun variaveis(ctx: Context): Map<String, String> {
        val prefixo = prefixo(ctx).path
        return mapOf(
            "PREFIX" to prefixo,
            "HOME" to casa(ctx).path,
            "PATH" to "$prefixo/bin:${ficheiros(ctx).path}/bin:/system/bin",
            "TMPDIR" to "$prefixo/tmp",
            "TERMUX__PREFIX" to prefixo,
            "TERMUX__ROOTFS" to ficheiros(ctx).path,
            "TERMUX__HOME" to casa(ctx).path,
            "TERMUX_APP__DATA_DIR" to dados(ctx),
            "TERMUX_APP_PACKAGE_MANAGER" to "apt",
            "TERMUX_VERSION" to "0.118.0",
            "TERMUX_PKG_NO_MIRROR_SELECT" to "1", // impede o pkg de trocar o nosso repositório
        )
    }
}
