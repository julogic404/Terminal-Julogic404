# Instala pacotes já descarregados, sem rede.
if [ "$#" -eq 0 ]; then
    echo "Uso: jl-offline <pacote>...   |   jl-offline lista"
    exit 1
fi
if [ "$1" = lista ]; then
    ls "$PREFIX/var/cache/apt/archives" 2>/dev/null | sed -n 's/\.deb$//p'
    exit 0
fi
exec apt-get install --no-download "$@"
