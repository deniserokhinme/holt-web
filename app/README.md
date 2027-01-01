[← Holt Web](../README.md)

# Holt Web documentation

Each document lives next to the code it describes.

### Using it
- [Features](src/main/java/dev/erokhin/holt/web/state/README.md) — home screen, tabs, menu, history, settings, updates.
- [Remote buttons](src/main/java/dev/erokhin/holt/web/input/README.md) — the cursor, the top bar, screen edges, full-screen videos, the phone as a remote.
- [Phone, copy & paste](src/main/assets/helper/README.md) — links and photos from a phone via Holt Drop, copying and pasting text, and the built-in extension behind it.

### Making it
- [Build](#build) · [Tests](#tests) · [Ready-made APKs and releases](../.github/workflows/README.md) · [Licenses](#licenses) — on this page and next to the workflows.
- [Code structure](src/main/java/dev/erokhin/holt/web/README.md) — the layers and what each part does.

## Build
1. Open the `holt-web` folder in Android Studio (File → Open) and wait for Gradle Sync —
   it downloads the Android SDK, GeckoView and Compose.
2. Build the APK: **Build → Generate App Bundles or APKs → Build APK(s)**,
   or in a terminal in the project folder:
   ```bash
   ./gradlew assembleGithubRelease
   ```
   Output: one APK per processor in `app/build/outputs/apk/github/release/`:
   `app-github-arm64-v8a-release.apk` (most TVs) and `app-github-armeabi-v7a-release.apk` (32-bit systems).

### GitHub and Google Play builds
Two flavors of the same app, with the same id and key (so each one updates the other):
- **github**: the releases on GitHub, the Downloader code. It updates itself from there
  (Settings → About) and installs Holt Drop from its releases.
- **play**: for Google Play, which does the updating: no updater of its own, no About → Updates,
  Holt Drop is a link to its releases page, and no `SYSTEM_ALERT_WINDOW`
  ([`src/play/AndroidManifest.xml`](src/play/AndroidManifest.xml)). `./gradlew bundlePlayRelease`
  builds the bundle for Play Console (`app/build/outputs/bundle/playRelease/`); CI builds it too,
  as an artifact of its own, never in the GitHub release.

In code the difference is one flag, `BuildConfig.PLAY_STORE_BUILD` (see `Updater.enabled`,
`HoltDrop.canInstall`).

### Signing
To install new builds over old ones, they all need the same key. Locally it's used when these
variables are set: `HOLT_KEYSTORE` (path to the keystore), `HOLT_KEYSTORE_PASSWORD`,
`HOLT_KEY_ALIAS`, `HOLT_KEY_PASSWORD`. Without them the build is signed with the debug key, which is
enough for your own TV. For GitHub Actions, see [the workflows](../.github/workflows/README.md#signing).

### Versions
**year.minor.patch**: `2026.1.0`, `2026.1.1`, `2026.2.0`, then `2027.1.0` in a new year.
`versionName` is in [`build.gradle.kts`](build.gradle.kts); the version code follows from it
(2026.1.0 → 20260100).

### Install on the TV
Turn on developer options and wireless debugging on the TV; it shows the IP address and port.
```bash
T=<ip:port>   # e.g. 192.168.1.50:5555
adb connect $T
adb -s $T shell getprop ro.product.cpu.abi   # arm64-v8a or armeabi-v7a
adb -s $T install -r app/build/outputs/apk/github/release/app-github-arm64-v8a-release.apk
```

## Tests
Unit tests live next to the code they check, in a `tests/` folder: `input/tests/`, `state/tests/`,
`data/tests/`, `util/tests/`. They run on the computer, without a TV:
```bash
./gradlew testGithubDebugUnitTest
```
The report: `app/build/reports/tests/testGithubDebugUnitTest/index.html`. GitHub Actions runs them before
every build, and a failing test stops the build and the release.

- Plain JUnit for logic without Android (the cursor's tap streaks, the phone's long press, versions).
- [Robolectric](https://robolectric.org) for code that needs Android: settings, button assignments,
  the history database, addresses.

How it's wired ([`build.gradle.kts`](build.gradle.kts)): the test source set reads `src/main/java`
but compiles only the `tests/` folders, and the app's own build leaves them out, so they never reach
the APK. Android Studio sees them as app code: JUnit and Robolectric are `compileOnly` for it, and
tests are run with Gradle (the command above, or the Gradle panel) rather than the gutter icons.

## Licenses
[MIT](../LICENSE). The GeckoView engine it's built on is Mozilla's, under the [MPL 2.0](https://www.mozilla.org/MPL/2.0/).

The parts it's built with and their licenses are listed in the app (Settings → About → Open-source
licenses); the texts are in [`src/main/assets/licenses`](src/main/assets/licenses).
The fonts in `src/main/res/font` are under the SIL Open Font License 1.1:
[Geist and Geist Mono](src/main/assets/licenses/ofl-geist.txt),
[Instrument Sans](src/main/assets/licenses/ofl-instrument-sans.txt).
