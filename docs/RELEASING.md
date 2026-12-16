# Releasing Universe Music (ngoloc2k4 fork)

## Version scheme

`appVersionName` in `app/build.gradle.kts` is the single source of
truth. Bump it for every release; `versionCode` is derived, never
edited by hand.

| Channel | versionName | versionCode |
| --- | --- | --- |
| Local / debug | `X.Y.Z-beta` | `X*10000 + Y*100 + Z` |
| Beta (push to `main`) | `X.Y.Z-beta.<run>` | base + CI run number |
| Stable (tag `vX.Y.Z`) | `X.Y.Z` | base + CI run number |

CI passes `-PbetaBuild` and `-PversionCodeOverride`, so every
published build has a higher `versionCode` than the previous one and
installs over it, including beta -> stable. The tag must match
`appVersionName` or the release workflow fails on purpose.

## Channels

- **Beta**: every push to `main` rebuilds the rolling `beta`
  prerelease (standalone APK + `SHA256SUMS.txt`). The in-app updater
  reads this release for beta users.
- **Stable**: push a `vX.Y.Z` tag after bumping `appVersionName`.
  Builds standalone + store APKs and creates the GitHub release with
  generated notes. The in-app updater reads `releases/latest`.
- **Manual**: `workflow_dispatch` on the release workflow builds a
  chosen channel as artifacts without publishing.

The `prod`/`dev`/`translations` branches inherited from upstream are
no longer part of the release flow.

## Signing key

Releases are signed with the fork's own key (generated 16/12/2026,
RSA 4096, alias `universe-music`, valid until 2054, SHA-256 fingerprint
`FC:AC:57:80:44:45:2D:09:92:1D:6F:09:24:98:22:AC:75:E3:62:45:E7:E1:EB:24:89:E8:DD:B6:74:C0:E8:1B`).

Consequences to remember:

- Fork builds **cannot install over upstream builds** (different
  signature, same `applicationId` for now). Uninstall first, or wait
  for the fork-identity decision (own `applicationId`/name).
- Losing the keystore means no future build can update installed
  copies. Keep an offline backup of the `.jks` file and its password.

CI reads four repository secrets: `SIGNING_KEY` (base64 of the
keystore), `KEY_STORE_PASSWORD`, `ALIAS`, `KEY_PASSWORD`. The
workflow fails loudly if `SIGNING_KEY` is missing instead of
publishing an unsigned APK. Never commit the keystore or
`keystore.properties` (both gitignored).

Local release build: put the keystore next to `app/`, create
`keystore.properties` with `storeFile`, `storePassword`, `keyAlias`,
`keyPassword`, then `./gradlew assembleStandaloneRelease -Pbeta=false`.

## Checklist for a stable release

1. Bump `appVersionName`, merge to `main`, wait for beta CI + beta
   prerelease to go green.
2. Test the beta APK on a real device.
3. Tag `vX.Y.Z` and push the tag.
4. Verify the release assets and `SHA256SUMS.txt`, then edit the
   generated notes if needed.
