# Contributing to Universe Music (ngoloc2k4 fork)

Universe Music is an independent project originally based on
[Umihi Music](https://github.com/ilianoKokoro/umihi-music) by ilianoKokoro
(GPL-3.0). Original credit and the GPL-3.0 license stay intact; development
continues independently here.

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
- English is the primary language of this fork. Existing locale files
  are kept as-is; new strings may stay English-only until someone
  translates them. There is no translation platform: translation
  contributions come as normal pull requests editing
  `values-<locale>/strings.xml` directly.
- Count strings must use `<plurals>` (one/other/few/many as the
  language needs), never string concatenation or a plain `%d songs`.
- Do not copy English text into a locale file to fake completeness;
  Android falls back to English for missing strings, which is honest.

## Releases and signing

Versioning, beta/stable channels, and the fork signing key are
documented in [docs/RELEASING.md](docs/RELEASING.md). Never commit a
keystore or `keystore.properties`; both are gitignored.
