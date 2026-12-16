# Contributing to Umihi Music (ngoloc2k4 fork)

This is a personal fork of
[ilianoKokoro/umihi-music](https://github.com/ilianoKokoro/umihi-music)
(GPL-3.0). Upstream credit and license stay intact; fork-specific
changes land here first and may be proposed upstream when they fit.

## Ground rules

- Be respectful; the [Code of Conduct](CODE_OF_CONDUCT.md) applies.
- Search existing issues before opening a new one. Include device,
  Android version, app version (beta builds show `-beta.<build>`),
  and steps to reproduce.
- Security reports go through GitHub private vulnerability reporting
  on this repo, not public issues. See [SECURITY.md](SECURITY.md).

## Development setup

- JDK 21 (Temurin), Android SDK 37.
- Build the debug variant: `./gradlew assembleStandaloneDebug`
- Unit tests: `./gradlew testStandaloneDebugUnitTest`
- Lint: `./gradlew lintStandaloneDebug` (currently non-blocking in CI
  while upstream lint debt is cleaned up; do not add new errors).

Flavors: `standalone` (GitHub release, in-app updater enabled) and
`store` (updater removed). Build types: `debug` (`.debug` suffix),
`release` (minified, signed when `keystore.properties` exists),
`diagnostic`.

## Branches and pull requests

- `main` is the only long-lived branch. Beta builds publish from it;
  stable releases are `vX.Y.Z` tags (see [docs/RELEASING.md](docs/RELEASING.md)).
- Branch names: `feat/...`, `fix/...`, `chore/...`.
- Keep PRs focused; CI (`.github/workflows/ci.yml`) must be green.
  Docs-only changes skip CI.
- Commit style: Conventional Commits (`feat:`, `fix:`, `chore(i18n):`).

## Translations (i18n)

- Source strings: `app/src/main/res/values/strings.xml`. English is the
  source language; every user-visible string goes there first.
- Do not hand-edit `values-*/strings.xml` translation files except for
  the source language and urgent fixes; translations are managed in
  Crowdin and synced by PR (`.github/workflows/crowdin-sync.yml`).
- Count strings must use `<plurals>` (one/other/few/many as the
  language needs), never string concatenation or a plain `%d songs`.
- Untranslated strings must not be exported from Crowdin; Android
  falls back to English, which is honest, unlike English text copied
  into a locale file pretending to be translated.

## Releases and signing

Versioning, beta/stable channels, and the fork signing key are
documented in [docs/RELEASING.md](docs/RELEASING.md). Never commit a
keystore or `keystore.properties`; both are gitignored.
