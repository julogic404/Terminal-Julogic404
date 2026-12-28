#!/usr/bin/env python3
# Copyright 2026 JuLogic 404
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
"""Liga o módulo do terminal a um projeto Android. Pode correr várias vezes.

Uso: instalar.py <raiz do julogic-terminal> <raiz do projeto> [--modulo-app app] [--sem-ajustar-sdk]
"""
import argparse
import re
import shutil
from pathlib import Path

a = argparse.ArgumentParser()
a.add_argument("origem", type=Path)
a.add_argument("projeto", type=Path)
a.add_argument("--modulo-app", default="app")
a.add_argument("--sem-ajustar-sdk", action="store_true")
a.add_argument("--repo", default="")
a.add_argument("--app-id", default="")
args = a.parse_args()


def achar(pasta, nome):
    for f in (pasta / f"{nome}.gradle.kts", pasta / f"{nome}.gradle"):
        if f.exists():
            return f
    raise SystemExit(f"Não encontrei {nome}.gradle(.kts) em {pasta}")


def acrescentar(f, texto, aviso):
    f.write_text(f.read_text().rstrip() + "\n\n" + texto.strip() + "\n")
    print(f"{f.name}: {aviso}")


app_dir = args.projeto / args.modulo_app
settings = achar(args.projeto, "settings")
raiz = achar(args.projeto, "build")
app = achar(app_dir, "build")

# 1. Módulo
destino = args.projeto / "terminal"
if destino.exists() and not (destino / "src/main/kotlin/ao/julogic/terminal").exists():
    raise SystemExit("Já existe uma pasta 'terminal' que não é o JuLogic Terminal. Nada foi alterado.")
shutil.rmtree(destino, ignore_errors=True)
shutil.copytree(args.origem / "modulo/terminal", destino)

# 2. settings: módulo e JitPack
if not re.search(r"""include\b[^\n]*['"]:terminal['"]""", settings.read_text()):
    acrescentar(settings, 'include(":terminal")', "módulo :terminal")
if "jitpack.io" not in settings.read_text():
    url = 'url = uri("https://jitpack.io")' if settings.suffix == ".kts" else 'url "https://jitpack.io"'
    acrescentar(settings, f"""
dependencyResolutionManagement {{
    repositories {{
        maven {{ {url} }}
    }}
}}""", "repositório JitPack")

# 3. Plugin Kotlin declarado na raiz (o módulo pede-o sem versão)
texto = raiz.read_text()
if not re.search(r"kotlin[.\-_]?android|kotlin\([\"']android|kotlin-gradle-plugin", texto):
    linha = 'id("org.jetbrains.kotlin.android") version "2.0.21" apply false'
    texto, n = re.subn(r"(?m)^plugins\s*\{", lambda m: m.group(0) + "\n    " + linha, texto, count=1)
    if not n:
        raise SystemExit("Adicione o plugin Kotlin Android ao build.gradle da raiz (ver README).")
    raiz.write_text(texto)
    print(f"{raiz.name}: plugin Kotlin Android")

# 4. App: dependência e SDK
if not re.search(r"""project\(\s*['"]:terminal['"]""", app.read_text()):
    acrescentar(app, 'dependencies {\n    implementation(project(":terminal"))\n}', "dependência :terminal")

if not args.sem_ajustar_sdk:
    texto = app.read_text()
    texto = re.sub(r"(targetSdk(?:Version)?\s*=?\s*)\d+", r"\g<1>28", texto)
    texto = re.sub(r"(compileSdk(?:Version)?\s*=?\s*)(\d+)",
                   lambda m: m.group(1) + str(max(36, int(m.group(2)))), texto)
    app.write_text(texto)
    if not re.search(r"targetSdk(?:Version)?\s*=?\s*28\b", texto):
        print("::warning::Defina targetSdk = 28 na app, senão os pacotes não executam.")
    if "ExpiredTargetSdkVersion" not in texto:
        regra = ('disable += "ExpiredTargetSdkVersion"' if app.suffix == ".kts"
                 else "disable 'ExpiredTargetSdkVersion'")
        acrescentar(app, f"android {{\n    lint {{\n        {regra}\n    }}\n}}", "lint do targetSdk")

# 5. minSdk < 24: autorizar a biblioteca do Termux no manifesto da app
minimo = re.search(r"minSdk(?:Version)?\s*=?\s*(\d+)", app.read_text())
manifesto = app_dir / "src/main/AndroidManifest.xml"
texto = manifesto.read_text()
if (not minimo or int(minimo.group(1)) < 24) and "com.termux.view" not in texto:
    if "tools:overrideLibrary" in texto:
        raise SystemExit("Junte com.termux.view,com.termux.terminal ao tools:overrideLibrary do manifesto.")
    if "xmlns:tools" not in texto:
        texto = texto.replace("<manifest", '<manifest xmlns:tools="http://schemas.android.com/tools"', 1)
    texto = re.sub(r"(<manifest\b[^>]*>)",
                   r'\1\n\n    <uses-sdk tools:overrideLibrary="com.termux.view,com.termux.terminal" />',
                   texto, count=1)
    manifesto.write_text(texto)
    print("AndroidManifest.xml: overrideLibrary")

# 6. AndroidX
props = args.projeto / "gradle.properties"
texto = props.read_text() if props.exists() else ""
if not re.search(r"(?m)^android\.useAndroidX\s*=\s*true", texto):
    texto = re.sub(r"(?m)^android\.useAndroidX\s*=.*\n?", "", texto)
    props.write_text(texto.rstrip() + "\nandroid.useAndroidX=true\n")
    print("gradle.properties: AndroidX")

# 7. De onde o Gradle descarrega os binários
ident = args.app_id
if not ident:
    achado = re.search(r"""(?m)^\s*applicationId[\s=(]+["']([^"']+)["']""", app.read_text())
    ident = achado.group(1) if achado else ""
if args.repo and ident:
    texto = re.sub(r"(?m)^julogic\.terminal\.(repo|appId)=.*\n?", "", props.read_text() if props.exists() else "")
    props.write_text(texto.rstrip() + f"\njulogic.terminal.repo={args.repo}\njulogic.terminal.appId={ident}\n")
else:
    print("::warning::Sem --repo ou applicationId: a app compila sem pkg.")

# Binários copiados por versões anteriores (ficariam desatualizados)
for f in app_dir.glob("src/main/jniLibs/*/libtermux-bootstrap.so"):
    f.unlink()
shutil.rmtree(app_dir / "src/main/assets/julogic-terminal", ignore_errors=True)

print("Terminal ligado ao projeto.")
