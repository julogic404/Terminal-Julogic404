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

# Repositório oficial do Termux, como fonte ADICIONAL. Esses binários só funcionam no caminho
# /data/data/com.termux, por isso correm com PRoot (instalado apenas se usar este comando).
# Só são descarregados o pacote pedido e as dependências. Scripts de pós-instalação não correm.
set -e
BASE="$PREFIX/var/lib/jl-oficial"
RAIZ="$BASE/raiz"
ALVO=/data/data/com.termux
URL="${JL_REPO_OFICIAL:-https://packages-cf.termux.dev/apt/termux-main}"

ajuda() {
    echo "Uso:"
    echo "  jl-oficial instalar <pacote>...   descarrega (ou usa a cache) e instala"
    echo "  jl-oficial correr <comando>...    executa um comando instalado"
}

preparar() {
    mkdir -p "$BASE/state/lists/partial" "$BASE/cache/archives/partial" "$BASE/extraidos" "$RAIZ$ALVO"
    [ -f "$BASE/status" ] || : > "$BASE/status"
    echo "deb $URL stable main" > "$BASE/sources.list"
}

apt_oficial() {
    apt-get -o Dir::Etc::sourcelist="$BASE/sources.list" -o Dir::Etc::sourceparts=- \
        -o Dir::State="$BASE/state" -o Dir::State::status="$BASE/status" \
        -o Dir::Cache="$BASE/cache" -o APT::Keep-Downloaded-Packages=true "$@"
}

instalar() {
    preparar
    apt_oficial update || echo "Sem rede: a usar as listas e a cache já descarregadas."
    apt_oficial -y -d install "$@"
    # Lista exata dos ficheiros necessários: o pacote pedido e as dependências
    apt_oficial -s install "$@" | awk '/^Inst /{v=$3; sub(/^\(/,"",v); print $2, v}' |
    while read -r nome versao; do
        v=$(printf '%s' "$versao" | sed 's/:/%3a/g')
        for deb in "$BASE/cache/archives/${nome}_${v}_"*.deb; do
            [ -f "$deb" ] || { echo "Falta o ficheiro de $nome $versao" >&2; exit 1; }
            marca="$BASE/extraidos/$(basename "$deb")"
            [ -f "$marca" ] && continue
            dpkg-deb -x "$deb" "$RAIZ"
            : > "$marca"
        done
    done
    echo "Instalado. Execute com: jl-oficial correr <comando>"
}

correr() {
    preparar
    command -v proot >/dev/null || pkg install -y proot
    unset LD_PRELOAD
    u="$ALVO/files/usr"
    exec proot -b "$RAIZ$ALVO:$ALVO" env PREFIX="$u" PATH="$u/bin:$PATH" \
        LD_LIBRARY_PATH="$u/lib" "$@"
}

acao="${1:-}"
[ "$#" -gt 0 ] && shift
case "$acao" in
    instalar) [ "$#" -gt 0 ] || { ajuda; exit 1; }; instalar "$@" ;;
    correr) [ "$#" -gt 0 ] || { ajuda; exit 1; }; correr "$@" ;;
    *) ajuda ;;
esac
