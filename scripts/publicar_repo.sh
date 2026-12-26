#!/usr/bin/env bash
# Uso: publicar_repo.sh <pasta com .deb> <pasta do repositório apt>
# Junta aos pacotes já publicados (não apaga a outra arquitetura).
# Assina o repositório se APT_GPG_PRIVATE_KEY estiver definida.
set -euo pipefail
debs=$(cd "$1" && pwd); mkdir -p "$2"; repo=$(cd "$2" && pwd)
mkdir -p "$repo/pool"
for deb in "$debs"/*.deb; do
    # O GitHub recusa ficheiros com 100 MB ou mais
    if [ "$(stat -c%s "$deb")" -ge 99000000 ]; then
        echo "::warning::Ignorado (demasiado grande): $(basename "$deb")"; continue
    fi
    cp -f "$deb" "$repo/pool/"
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
