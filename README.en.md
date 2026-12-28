# JuLogic Terminal · julogic404

[Português](README.md) · **English**

Reusable Android terminal: a module (`modulo/terminal`) and a Linux environment compiled per app.

## Add it to your app

Requirements: a Gradle project with `gradlew`, AGP 8.9.1+, Kotlin 2.0+, AndroidX.

1. Copy `integracao/julogic-terminal.yml` into your app's `.github/workflows/`.
2. Edit the **PERSONALIZE AQUI** (customize here) block.
3. Go to Actions > **JuLogic Terminal - instalar na app** > Run workflow.
4. Open the terminal wherever you like:

```kotlin
startActivity(Intent(this, ao.julogic.terminal.ui.TerminalActivity::class.java))
```

The workflow copies the module to `terminal/` (replacing any previous version), edits Gradle and the
manifest, builds, and commits only if the build succeeds. The binaries (over 100 MB, GitHub's limit)
are not stored in git: Gradle downloads them from the release at build time, so the first build
needs network access.

Note: `targetSdk 28` is required to run packages, and it prevents publishing on the Play Store.
If the build you install uses `applicationIdSuffix`, the package name changes and the binaries will not work.

## Binaries (`pkg install`)

They are compiled for each `applicationId`, because the path `/data/data/<id>/files/usr`
is hard-coded into them.

- If you maintain this repository: Actions > **JuLogic Terminal - compilar e publicar**, with your app's `applicationId`.
- Other developers: fork it, run the same workflow, and set `TERMINAL_REPO` to your fork.
- Optional: the `TERMINAL_TOKEN` secret in your app (a token with Actions: write permission on this
  repository) lets the workflow request the build on its own.
- After the first build: Settings > Pages > `gh-pages`.

Without binaries, the app still builds and the terminal uses the Android shell.

## Signing (optional)

Set the `APT_GPG_PRIVATE_KEY` and `APT_GPG_PASSPHRASE` secrets. The module uses `[trusted=yes]`, so it does not yet require or verify the signature.

## Customization

`TerminalJulogic.config = ConfigTerminal(nome = "...", comandos = listOf(...))`

## Documents (in Portuguese)

[Contributing](CONTRIBUTING.md) · [Code of Conduct](CODE_OF_CONDUCT.md) · [Privacy](PRIVACY.md) · [Security](SECURITY.md) · [Third-party notices](THIRD_PARTY_NOTICES.md)

## License

Copyright 2026 JuLogic 404. Licensed under the [Apache License 2.0](LICENSE). Third-party binaries keep their own licenses.
