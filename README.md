# JuLogic Terminal · julogic404

Constrói o ambiente Linux (bootstrap Termux + repositório apt) usado pelas apps JuLogic.
Este repositório é público; as apps só recebem os binários.

## Uma compilação por aplicação
Os binários têm o caminho `/data/data/<applicationId>/files/usr` gravado dentro deles.
O código, as receitas e o módulo são os mesmos para todas as apps, mas o bootstrap e os
`.deb` são compilados para cada `applicationId`. O da app A não funciona na app B.

## Usar
1. Actions > **JuLogic Terminal - compilar e publicar** > indicar o `applicationId`.
2. Settings > Pages > Deploy from a branch > `gh-pages`.
3. No repositório da app: correr **Terminal - receber binários**.

| Onde | O quê |
|---|---|
| Release `bootstrap-<applicationId>-<arch>` | `libtermux-bootstrap.so` e metadados |
| `gh-pages/<applicationId>/` | repositório apt (as duas arquiteturas) |

Os `.deb` não se guardam no `main`: ficam no `gh-pages` (máximo 99 MB por ficheiro;
o GitHub Pages recomenda até 1 GB no total).

## Assinatura (opcional)
Com os secrets `APT_GPG_PRIVATE_KEY` e `APT_GPG_PASSPHRASE`, o repositório apt é assinado.
O módulo atual da app usa `[trusted=yes]`, por isso ainda não exige a assinatura.

## Integrar noutra app
Copiar o módulo `terminal/` (JitPack + `targetSdk 28`) e o `receber-terminal.yml`.
O banner JuLogic404 vem no módulo.
