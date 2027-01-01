[← Documentation](../../app/README.md)

# Ready-made APKs and releases (GitHub Actions)

## Build APK — [`build.yml`](build.yml)
Every push to `main` and every pull request builds the APKs: Actions → *Build APK* → the run → *Artifacts*.
One job, *build*: first the [unit tests](../../app/README.md#tests), then it builds and signs the
APKs (the GitHub build), and the bundle for Google Play (the Play build, see
[the two builds](../../app/README.md#github-and-google-play-builds)), which is an artifact of its
own (`…-play`) and never goes into a release. A failing test stops the build and the release (its report is uploaded as *test-report*),
also for the GeckoView workflows below, which start this one.

## Unit tests — [`test.yml`](test.yml)
The unit tests alone, by hand: Actions → *Unit tests* → *Run workflow*. When a test fails, its
report is uploaded as *test-report*.

A `v*` tag also publishes a GitHub Release with `holt-web-<version>-arm64-v8a.apk` and
`holt-web-<version>-armeabi-v7a.apk`; Holt Web finds its updates there. Next to them is
`holt-web-<version>-sbom.cdx.json`, the SBOM: every library in the APKs with its version
(CycloneDX, `./gradlew :app:cyclonedxDirectBom` builds it locally). And `holt-web-tv.apk`: the
armeabi-v7a APK again, which runs on every ARM TV, at an address that stays the same from release
to release (`releases/latest/download/holt-web-tv.apk`), for installing with a Downloader code.
The updater leaves it out (64-bit TVs move to the arm64-v8a APK with the next update). The release's description
is the commits since the previous tag, one line each (merges left out), so commit messages are
written for people: Holt Web shows them in its update window. Below them come the SHA-256 of
each file; the update window leaves those out.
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

## Dependabot — [`dependabot.yml`](../dependabot.yml)
Once a month, two pull requests: one with every newer library and Gradle plugin, one with the
newer GitHub Actions. They build and test like any pull request (the APK in its artifacts can be
tried first); merge when *build* passes and the app still works, or leave it open: it's updated in
place when even newer versions come out. If one update breaks something, fix it in that pull
request, or leave that one out with an `ignore` entry. GeckoView is left out: the GeckoView
update above takes care of it.

## GeckoView release — [`geckoview-release.yml`](geckoview-release.yml)
Merging the pull request of a new Firefox version is the release: it raises the minor version
(2026.1.3 → 2026.2.0), tags it and publishes it.

## Rules for `main`
A ruleset (Settings → Rules → Rulesets → *main: unit tests required*) lets a pull request into
`main` be merged only when **build** (the tests and the APKs) has passed.
Two can push to `main` directly: the repository admin, and the deploy key the GeckoView workflows
use for their version commits and tags (secret `HOLT_DEPLOY_KEY`, Settings → Deploy keys).
The workflow's own token can't be allowed that on a personal repository; pushes with the deploy
key also start other workflows, so a pushed tag starts *Build APK* by itself.

## Signing
To install new builds over old ones, they all need the same key. Add it as repository secrets
(Settings → Secrets and variables → Actions):
`HOLT_KEYSTORE_BASE64` (`base64 -i holt.jks`), `HOLT_KEYSTORE_PASSWORD`, `HOLT_KEY_ALIAS`,
`HOLT_KEY_PASSWORD`. Without them each build is signed with a new debug key.
