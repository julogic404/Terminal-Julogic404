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
# Extrai de um log de compilação/testes SÓ as linhas relevantes para erros.
#
# Uso: extract-errors.sh <log-de-entrada> <ficheiro-de-saída>
#
# Apanha, por ordem de aparecimento e sem repetições:
#   - o bloco "* What went wrong:" do Gradle (a causa resumida da falha)
#   - erros do Kotlin ("e: ...", "Unresolved reference")
#   - erros do javac / AAPT / lint ("error:")
#   - testes falhados ("... FAILED" + as linhas de detalhe que se seguem)
#   - "Execution failed for task", "Caused by:", "BUILD FAILED", tracebacks de Python
# Se nada corresponder, guarda as últimas 40 linhas do log para não ficar vazio.

log="${1:?indique o log de entrada}"
out="${2:?indique o ficheiro de saída}"

if [ ! -s "$log" ]; then
  echo "Sem log de compilação (a falha ocorreu antes de o comando arrancar)." > "$out"
  exit 0
fi

awk '
  /^\* What went wrong:/ { inblock = 1 }
  /^\* Try:/             { inblock = 0 }
  inblock                { print; next }

  after > 0 && /^[ \t]+/ { print; after--; next }
  { after = 0 }

  {
    low = tolower($0)
    if ($0 ~ /^e: /                    ||
        low ~ /error:/                 ||
        $0 ~ /Unresolved reference/    ||
        $0 ~ /Execution failed for task/ ||
        $0 ~ /^FAILURE: Build failed/  ||
        $0 ~ /BUILD FAILED/            ||
        $0 ~ /^Caused by:/             ||
        $0 ~ /^Traceback \(most recent call last\)/ ||
        $0 ~ /^::error/) {
      if (!seen[$0]++) print
      next
    }
    if ($0 ~ / FAILED$/) {
      if (!seen[$0]++) print
      after = 6
    }
  }
' "$log" > "$out"

if [ ! -s "$out" ]; then
  {
    echo "Nenhuma linha de erro reconhecida. Últimas 40 linhas do log:"
    echo "----------------------------------------------------------"
    tail -n 40 "$log"
  } > "$out"
fi
