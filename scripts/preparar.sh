#!/usr/bin/env bash
# Uso: preparar.sh <clone do termux-packages> <applicationId>
set -euo pipefail
cd "$1"; pacote=$2

sed -i "s|^TERMUX_APP__PACKAGE_NAME=.*|TERMUX_APP__PACKAGE_NAME=\"$pacote\"|" scripts/properties.sh
grep -q "^TERMUX_APP__PACKAGE_NAME=\"$pacote\"" scripts/properties.sh

# O contentor só permite escrever em output/
sed -i 's|"$TERMUX_PACKAGES_DIRECTORY/"$|"$TERMUX_PACKAGES_DIRECTORY/output/"|' scripts/build-bootstraps.sh
grep -q '"$TERMUX_PACKAGES_DIRECTORY/output/"$' scripts/build-bootstraps.sh

# O pixman também é publicado no x.org; o cairographics.org falhou por timeout nos runners.
# O termux-packages continua a validar o SHA-256, por isso um ficheiro diferente é recusado.
for f in */libpixman/build.sh; do
    [ -f "$f" ] && sed -i 's|https://cairographics.org/releases/|https://www.x.org/releases/individual/lib/|' "$f"
done
