# julogic404 — configuração do shell (gerada automaticamente; não edite)

# Banner "JuLogic404": numa só linha; se o terminal for estreito demais, só o nome.
_jl_cols=${COLUMNS:-0}
case "$_jl_cols" in ''|*[!0-9]*) _jl_cols=0 ;; esac
if [ "$_jl_cols" -le 0 ]; then
    set -- $(stty size 2>/dev/null)
    _jl_cols=${2:-0}
    case "$_jl_cols" in ''|*[!0-9]*) _jl_cols=0 ;; esac
fi
if [ "$_jl_cols" -ge "${JL_BANNER_COLUNAS:-38}" ]; then _jl_b="$JL_BANNER"; else _jl_b="$JL_BANNER_CURTO"; fi
[ -n "$_jl_b" ] && [ -f "$_jl_b" ] && cat "$_jl_b"
unset _jl_cols _jl_b

_jl_cwd() {
    case "$PWD" in
        "$HOME") printf '~' ;;
        "$HOME"/*) printf '~/%s' "${PWD#"$HOME"/}" ;;
        *) printf '%s' "$PWD" ;;
    esac
}
PS1='$(printf "\033[1;32m")$(_jl_cwd)$(printf "\033[0m") $ '

alias ll='ls -la'
alias la='ls -A'

help() { cat "$JL_AJUDA"; }

# Vai para a pasta dos projetos.
projetos() {
    if [ -n "$JL_PROJETOS" ] && [ -d "$JL_PROJETOS" ]; then
        cd "$JL_PROJETOS"
    else
        echo "Pasta de projetos indisponível (falta a permissão de armazenamento?)."
    fi
}

# Pede algo à app através do título do terminal (lido por SessaoTerminal.onTitleChanged).
_jl_app() { printf '\033]0;julogic:%s\007' "$1"; sleep 1; printf '\033]0;\007'; }
