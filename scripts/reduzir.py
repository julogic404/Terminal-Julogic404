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
"""Tira do bootstrap os pacotes que só serviram para compilar.

O build-bootstraps.sh do Termux inclui todos os .deb compilados. Aqui ficam apenas os pacotes
base, os extra pedidos e as dependências de execução. Os .deb continuam no repositório apt.

Também troca /data/data/com.termux pelo caminho da app nos ficheiros de texto: o termux-tools
fica com o caminho do Termux quando é compilado para outro pacote.

Uso: reduzir.py <entrada.zip> <saída.zip> <extras separados por vírgula> <applicationId>
"""
import re
import sys
import zipfile

# A mesma lista do scripts/build-bootstraps.sh do termux-packages
BASE = """apt bash libbz2 command-not-found coreutils dash diffutils findutils gawk grep gzip less
procps psmisc sed tar termux-core termux-exec termux-keyring termux-tools util-linux ed
debianutils dos2unix inetutils lsof nano net-tools patch unzip libmount""".split()

entrada, saida = sys.argv[1:3]
app_id = sys.argv[4]
extras = [p for p in (sys.argv[3] if len(sys.argv) > 3 else "").replace(" ", "").split(",") if p]

z = zipfile.ZipFile(entrada)
estado = z.read("var/lib/dpkg/status").decode()
pacotes, virtuais = {}, {}
for bloco in re.split(r"\n\s*\n", estado):
    campos = dict(re.findall(r"(?m)^([\w-]+): *(.*)$", bloco))
    if "Package" in campos:
        pacotes[campos["Package"]] = (campos, bloco)
for nome, (campos, _) in pacotes.items():
    for v in campos.get("Provides", "").split(","):
        if v.strip():
            virtuais.setdefault(v.split()[0], nome)


def resolver(nome):
    return nome if nome in pacotes else virtuais.get(nome)


fica, falta, fila = set(), [], BASE + extras
while fila:
    pedido = fila.pop()
    nome = resolver(pedido)
    if not nome:
        falta.append(pedido)
        continue
    if nome in fica:
        continue
    fica.add(nome)
    campos = pacotes[nome][0]
    for chave in ("Pre-Depends", "Depends"):
        for grupo in filter(str.strip, campos.get(chave, "").split(",")):
            opcoes = [re.split(r"[\s(:]", o.strip())[0] for o in grupo.split("|")]
            fila.append(next((o for o in opcoes if resolver(o)), opcoes[0]))
if falta:
    sys.exit(f"Dependências em falta no bootstrap: {', '.join(sorted(set(falta)))}")


def ficheiros(pacote):
    try:
        linhas = z.read(f"var/lib/dpkg/info/{pacote}.list").decode().splitlines()
    except KeyError:
        return set()
    return {m.group(1) for l in linhas if (m := re.match(r"/data/data/[^/]+/files/usr/(.+?)/?$", l))}


mantidos = set().union(*(ficheiros(p) for p in fica))
removidos = set().union(*(ficheiros(p) for p in pacotes if p not in fica)) - mantidos
prefixo_info = "var/lib/dpkg/info/"

with zipfile.ZipFile(saida, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as novo:
    for item in z.infolist():
        nome = item.filename
        limpo = nome.rstrip("/")
        if limpo in removidos and not item.is_dir():
            continue
        if nome.startswith(prefixo_info) and not item.is_dir():
            dono = nome[len(prefixo_info):].rsplit(".", 1)[0]
            if dono in pacotes and dono not in fica:
                continue
        dados = z.read(item)
        if nome == "var/lib/dpkg/status":
            dados = ("\n\n".join(b.strip() for n, (_, b) in pacotes.items() if n in fica) + "\n\n").encode()
        elif nome == "SYMLINKS.txt":
            linhas = dados.decode().splitlines()
            dados = "".join(
                l + "\n" for l in linhas if l.split("←")[-1].removeprefix("./") not in removidos
            ).encode()
        if not item.is_dir() and b"\0" not in dados:
            dados = dados.replace(b"/data/data/com.termux/", f"/data/data/{app_id}/".encode())
        novo.writestr(item, dados, compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)

print(f"{len(fica)} pacotes ficam, {len(pacotes) - len(fica)} saem: {' '.join(sorted(set(pacotes) - fica))}")
