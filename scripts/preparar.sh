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
