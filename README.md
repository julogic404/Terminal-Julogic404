# JuLogic Terminal · julogic404

Terminal Android reutilizável: módulo (`modulo/terminal`) e ambiente Linux compilado por app.

## Instalar na sua app

Requisitos: projeto Gradle com `gradlew`, AGP 8.9.1+, Kotlin 2.0+, AndroidX.

1. Copie `integracao/julogic-terminal.yml` para `.github/workflows/` da sua app.
2. Ajuste o bloco **PERSONALIZE AQUI**.
3. Actions > **JuLogic Terminal - instalar na app** > Run workflow.
4. Abra o terminal onde quiser:

```kotlin
startActivity(Intent(this, ao.julogic.terminal.ui.TerminalActivity::class.java))
```

O workflow copia o módulo para `terminal/` (substitui a versão anterior), edita o Gradle e o
manifesto, compila e só grava se a compilação passar. Os binários (mais de 100 MB, o limite do
GitHub) não vão para o git: o Gradle descarrega-os da release ao compilar, por isso a primeira
compilação precisa de rede.

Atenção: `targetSdk 28` é necessário para executar pacotes e impede publicar na Play Store.
Com `applicationIdSuffix` no build que instalar, o pacote muda e os binários não servem.

## Binários (`pkg install`)

São compilados para cada `applicationId`, porque o caminho `/data/data/<id>/files/usr`
fica gravado dentro deles.

- Quem gere este repositório: Actions > **compilar e publicar**, com o `applicationId` da app.
- Outros programadores: fazem fork, correm o mesmo workflow e põem o fork em `TERMINAL_REPO`.
- Opcional: o secret `TERMINAL_TOKEN` na app (token com permissão Actions: escrita neste
  repositório) faz o workflow pedir a compilação sozinho.
- Depois da primeira compilação: Settings > Pages > `gh-pages`.

Sem binários, a app compila na mesma e o terminal usa o shell do Android.

## Assinatura (opcional)
Secrets `APT_GPG_PRIVATE_KEY` e `APT_GPG_PASSPHRASE`. O módulo usa `[trusted=yes]`, ainda não a exige.

## Personalizar
`TerminalJulogic.config = ConfigTerminal(nome = "...", comandos = listOf(...))`

## Documentos
[Contribuir](CONTRIBUTING.md) · [Código de Conduta](CODE_OF_CONDUCT.md) · [Privacidade](PRIVACY.md) · [Segurança](SECURITY.md) · [Terceiros](THIRD_PARTY_NOTICES.md)

## Licença
Copyright 2026 JuLogic 404. Licenciado sob a [Apache License 2.0](LICENSE). Os binários de terceiros mantêm as suas licenças.
