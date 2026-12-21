[← Documentation](../../app/README.md)

# Ready-made APKs and releases (GitHub Actions)

## Build APK — [`build.yml`](build.yml)
Every push to `main` and every pull request builds the APKs: Actions → *Build APK* → the run → *Artifacts*.
First it runs *Unit tests* ([`test.yml`](test.yml)), then builds and signs the APKs. A failing test
stops the build and the release, also for the GeckoView workflows below, which start this one.

## Unit tests — [`test.yml`](test.yml)
Runs the [unit tests](../../app/README.md#tests). Started by *Build APK*, or by hand: Actions →
*Unit tests* → *Run workflow*. When a test fails, its report is uploaded as *test-report*.

A `v*` tag also publishes a GitHub Release with `holt-web-<version>-arm64-v8a.apk` and
`holt-web-<version>-armeabi-v7a.apk`; Holt Web finds its updates there. The release's description
is the commits since the previous tag, one line each (merges left out), so commit messages are
written for people: Holt Web shows them in its update window.
```bash
git tag v2026.2.0 && git push origin v2026.2.0
```
Before tagging, raise `versionName` in [`app/build.gradle.kts`](../../app/build.gradle.kts)
(see [Versions](../../app/README.md#versions)).

## GeckoView update — [`geckoview-update.yml`](geckoview-update.yml)
Every Monday it checks for a newer Firefox engine:
- **A newer build of the same Firefox version** is released on its own: GeckoView and the patch go
  up (2026.1.0 → 2026.1.1; the first one in a new year becomes 2027.1.0), and TVs update themselves.
- **A new Firefox version** comes as a pull request with a test APK instead: those sometimes need
  code changes, so try it on a TV first.

It can also be run by hand: Actions → *GeckoView update* → *Run workflow*.

## GeckoView release — [`geckoview-release.yml`](geckoview-release.yml)
Merging the pull request of a new Firefox version is the release: it raises the minor version
(2026.1.3 → 2026.2.0), tags it and publishes it.

## Rules for `main`
A ruleset (Settings → Rules → Rulesets → *main: unit tests required*) lets a pull request into
`main` be merged only when **test / test** has passed; *build* runs too but isn't required.
Two can push to `main` directly: the repository admin, and the deploy key the GeckoView workflows
use for their version commits and tags (secret `HOLT_DEPLOY_KEY`, Settings → Deploy keys).
The workflow's own token can't be allowed that on a personal repository; pushes with the deploy
key also start other workflows, so a pushed tag starts *Build APK* by itself.

## Signing
To install new builds over old ones, they all need the same key. Add it as repository secrets
(Settings → Secrets and variables → Actions):
`HOLT_KEYSTORE_BASE64` (`base64 -i holt.jks`), `HOLT_KEYSTORE_PASSWORD`, `HOLT_KEY_ALIAS`,
`HOLT_KEY_PASSWORD`. Without them each build is signed with a new debug key.
