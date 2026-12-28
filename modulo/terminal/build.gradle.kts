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

import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.net.URI
import java.security.MessageDigest

// Módulo autónomo: não depende do catálogo de versões (libs.*) do projeto anfitrião.
plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

// Os binários (mais de 100 MB) não vão para o git: são descarregados ao compilar.
val pastaBinarios: File = layout.buildDirectory.dir("julogic").get().asFile
val repoTerminal = providers.gradleProperty("julogic.terminal.repo").orNull.orEmpty()
val idApp = providers.gradleProperty("julogic.terminal.appId").orNull.orEmpty()

val julogicBinarios = tasks.register("julogicBinarios") {
    val destino = pastaBinarios
    val repo = repoTerminal
    val id = idApp
    outputs.upToDateWhen { false }
    doLast {
        if (repo.isEmpty() || id.isEmpty()) {
            logger.warn("Terminal: faltam julogic.terminal.repo / appId no gradle.properties")
            return@doLast
        }
        fun abrir(url: String) = URI(url).toURL().openConnection()
            .apply { connectTimeout = 30_000; readTimeout = 120_000 }
            .getInputStream()
        fun sha(f: File): String {
            val d = MessageDigest.getInstance("SHA-256")
            f.inputStream().use { entrada ->
                val bloco = ByteArray(1 shl 16)
                while (true) {
                    val n = entrada.read(bloco)
                    if (n < 0) break
                    d.update(bloco, 0, n)
                }
            }
            return d.digest().joinToString("") { "%02x".format(it) }
        }
        for ((arch, abi) in listOf("aarch64" to "arm64-v8a", "arm" to "armeabi-v7a")) {
            val base = "https://github.com/$repo/releases/download/bootstrap-$id-$arch"
            val lib = destino.resolve("jniLibs/$abi/libtermux-bootstrap.so")
            val somas = try {
                abrir("$base/SHA256SUMS.txt").bufferedReader().use { it.readLines() }
            } catch (e: FileNotFoundException) {
                lib.delete()
                logger.warn("Terminal: sem release para $id ($arch)")
                continue
            } catch (e: IOException) {
                logger.warn("Terminal: sem rede ($arch); ${if (lib.exists()) "uso a cópia guardada" else "sem pkg"}")
                continue
            }
            for (linha in somas) {
                val (soma, nome) = linha.trim().split(Regex("\\s+"), limit = 2)
                val alvo = when (nome) {
                    "libtermux-bootstrap.so" -> lib
                    "pacote.txt", "repositorio.txt" -> destino.resolve("assets/julogic-terminal/$nome")
                    else -> continue
                }
                if (alvo.exists() && sha(alvo) == soma) continue
                alvo.parentFile.mkdirs()
                val temporario = File(alvo.parentFile, "$nome.parte")
                abrir("$base/$nome").use { entrada -> temporario.outputStream().use { entrada.copyTo(it) } }
                if (sha(temporario) != soma) {
                    temporario.delete()
                    throw GradleException("Terminal: SHA-256 errado em $nome ($arch)")
                }
                alvo.delete()
                check(temporario.renameTo(alvo)) { "não foi possível gravar $alvo" }
            }
        }
    }
}

tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(julogicBinarios) }

android {
    sourceSets.getByName("main") {
        jniLibs.srcDir(pastaBinarios.resolve("jniLibs"))
        assets.srcDir(pastaBinarios.resolve("assets"))
    }

    namespace = "ao.julogic.terminal"
    resourcePrefix = "jlt_"
    compileSdk = 36

    defaultConfig {
        minSdk = 21
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.drawerlayout:drawerlayout:1.2.0")
    // Emulador e PTY do Termux (Apache 2.0), via JitPack
    implementation("com.termux.termux-app:terminal-view:0.118.0")
}
