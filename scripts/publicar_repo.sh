#!/usr/bin/env bash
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
# Uso: publicar_repo.sh <pasta com .deb> <pasta do repositório apt>
# Junta aos pacotes já publicados (não apaga a outra arquitetura).
# Assina o repositório se APT_GPG_PRIVATE_KEY estiver definida.
set -euo pipefail
debs=$(cd "$1" && pwd); mkdir -p "$2"; repo=$(cd "$2" && pwd)
mkdir -p "$repo/pool"

# Troca o caminho do Termux pelo da app nos ficheiros de texto do pacote
corrigir() {
    local t ficheiros
    t=$(mktemp -d)
    dpkg-deb -R "$1" "$t/p"
    # Há pacotes com scripts em 700; o dpkg-deb só volta a empacotar entre 0555 e 0775
    chmod 0755 "$t/p/DEBIAN"
    find "$t/p/DEBIAN" -type f \( -name preinst -o -name postinst -o -name prerm -o -name postrm -o -name config \) -exec chmod 0755 {} +
    ficheiros=$(grep -rIl "/data/data/com.termux/" "$t/p" || true)
    if [ -n "$ficheiros" ]; then
        while IFS= read -r f; do
            sed -i "s|/data/data/com\.termux/|/data/data/$APP_ID/|g" "$f"
        done <<< "$ficheiros"
        if [ -f "$t/p/DEBIAN/md5sums" ]; then
            (cd "$t/p" && find . -path ./DEBIAN -prune -o -type f -printf '%P\0' | xargs -0 -r md5sum > DEBIAN/md5sums)
        fi
        dpkg-deb --root-owner-group -Zxz -b "$t/p" "$1" >/dev/null
    fi
    rm -rf "$t"
}
for deb in "$debs"/*.deb; do
    # O GitHub recusa ficheiros com 100 MB ou mais
    if [ "$(stat -c%s "$deb")" -ge 99000000 ]; then
        echo "::warning::Ignorado (demasiado grande): $(basename "$deb")"; continue
    fi
    cp -f "$deb" "$repo/pool/"
    [ -n "${APP_ID:-}" ] && corrigir "$repo/pool/$(basename "$deb")"
done
cd "$repo"
archs=$(ls pool | sed -n 's/.*_\(aarch64\|arm\|i686\|x86_64\)\.deb$/\1/p' | sort -u | tr '\n' ' ')
for a in $archs; do
    d="dists/stable/main/binary-$a"; mkdir -p "$d"
    apt-ftparchive --arch "$a" packages pool > "$d/Packages"
    gzip -9kf "$d/Packages"
done
rm -f dists/stable/{Release,Release.gpg,InRelease}
tmp=$(mktemp)
apt-ftparchive -o APT::FTPArchive::Release::Origin=JuLogic -o APT::FTPArchive::Release::Label="JuLogic Terminal" \
    -o APT::FTPArchive::Release::Suite=stable -o APT::FTPArchive::Release::Codename=stable \
    -o APT::FTPArchive::Release::Components=main \
    -o APT::FTPArchive::Release::Architectures="$archs" release dists/stable > "$tmp"
mv "$tmp" dists/stable/Release
chmod 644 dists/stable/Release

if [ -n "${APT_GPG_PRIVATE_KEY:-}" ]; then
    export GNUPGHOME=$(mktemp -d)
    printf '%s' "$APT_GPG_PRIVATE_KEY" | gpg --batch --import
    assinar() { gpg --batch --yes --pinentry-mode loopback --passphrase "${APT_GPG_PASSPHRASE:-}" "$@"; }
    assinar --clearsign -o dists/stable/InRelease dists/stable/Release
    assinar --armor --detach-sign -o dists/stable/Release.gpg dists/stable/Release
    gpg --armor --export > julogic-archive-keyring.gpg
    rm -rf "$GNUPGHOME"
fi
