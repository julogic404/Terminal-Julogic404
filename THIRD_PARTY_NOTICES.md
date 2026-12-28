# Componentes de terceiros

A licença Apache 2.0 deste repositório cobre **apenas o código da JuLogic 404**. Não altera a licença de componentes de terceiros.

| Componente | Uso | Licença |
|---|---|---|
| [Termux terminal-view e terminal-emulator](https://github.com/termux/termux-app) 0.118.0 | emulador e vista | Apache 2.0 |
| AndroidX (core-ktx, appcompat, drawerlayout) | interface | Apache 2.0 |
| [termux-packages](https://github.com/termux/termux-packages) | receitas de compilação | ver o repositório |

## Binários distribuídos

O `libtermux-bootstrap.so` e o repositório apt contêm programas de terceiros (por exemplo, bash e coreutils sob GPL). Cada pacote mantém a sua licença.

Quem distribuir estes binários tem de cumprir essas licenças, incluindo disponibilizar o código-fonte correspondente nos casos GPL/LGPL. O commit do termux-packages usado fica em `termux-commit.txt` em cada release, e as alterações aplicadas estão em `scripts/`. Guardar apenas o commit pode não bastar: confirme que as fontes continuam acessíveis.
