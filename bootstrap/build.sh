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
# Uso: build.sh <bootstrap-ARCH.zip> <aarch64|arm> <pasta de saída>
set -euo pipefail
zip=$1; arch=$2; saida=$3
aqui=$(cd "$(dirname "$0")" && pwd)
case "$arch" in
    aarch64) cc=aarch64-linux-android24-clang ;;
    arm)     cc=armv7a-linux-androideabi24-clang ;;
    *) echo "arquitetura não suportada: $arch" >&2; exit 1 ;;
esac
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
cp "$zip" "$tmp/bootstrap.zip"
mkdir -p "$saida"
"$ANDROID_NDK_LATEST_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/$cc" \
    -shared -fPIC -Os -s -Wl,-z,max-page-size=16384 -Wa,-I,"$tmp" \
    "$aqui/bootstrap.c" "$aqui/blob.S" -o "$saida/libtermux-bootstrap.so"
