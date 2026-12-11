<p align="center">
  <img src="app/src/main/res/drawable-nodpi/banner_img.png" alt="Holt Web" width="480">
</p>

# Holt Web — a TV browser on Firefox's engine

Android TV / Google TV, GeckoView 161 engine, UI in Jetpack Compose.
Made for the remote: a cursor, a top bar, Firefox add-ons, history that stays on the TV.

## Screenshots
Scroll sideways →

<table>
  <tr>
    <td><img src="docs/screenshots/home.png" alt="Home screen" width="560"></td>
    <td><img src="docs/screenshots/browsing.png" alt="A site with the cursor" width="560"></td>
    <td><img src="docs/screenshots/menu.png" alt="Browser menu" width="560"></td>
    <td><img src="docs/screenshots/history.png" alt="History" width="560"></td>
    <td><img src="docs/screenshots/settings-appearance.png" alt="Appearance settings" width="560"></td>
    <td><img src="docs/screenshots/settings-remote.png" alt="Remote buttons" width="560"></td>
    <td><img src="docs/screenshots/intro-holt-drop.png" alt="Holt Drop card in the intro" width="560"></td>
  </tr>
  <tr>
    <td>Home: search, likes, recent sites (with the Christmas vibe on)</td>
    <td>A site in its desktop version, the cursor and the top bar</td>
    <td>The browser menu</td>
    <td>History by day, with search and filters</td>
    <td>Themes, fonts, home background</td>
    <td>Any remote button can do something else</td>
    <td>The intro on first launch: links from a phone with Holt Drop</td>
  </tr>
</table>

## Features
- Home screen: search or address, likes, recent sites, History and Settings buttons.
- Desktop versions of sites by default (a tab can switch from the menu), video and full screen.
- Cursor: a short arrow press moves 8 px, holding accelerates; the page scrolls at the top/bottom edge.
- Top bar: back, home, reload, site info, address, pinned add-ons, tabs, history, like, menu.
  Reached with ▲ at the top of a page; ◀ ▶ move between buttons, ▼ goes back to the page.
- Tabs: links that open a new window open a new tab; the tabs button shows all of them.
- Menu (Menu button on the remote, holding Back, or ☰ in the top bar): back/forward/reload/like,
  zoom, desktop/mobile site, tabs, history, likes, add-ons, settings.
- ▶ at the right edge opens the quick “History / Likes” panel.
- History by day with search and filters; delete entries, clear history, clear cookies per site or all.
  Saving history can be turned off (Settings → Sites & data), which also clears what's there.
- On start: the home screen, or the last session with all its tabs and their back/forward history
  (Settings → Sites & data → When Holt Web starts).
- Christmas vibe (Settings → Appearance): snow falls on the home screen and piles up on the cards;
  lumps break off the full drifts, roll to the bottom and build a snowman there.
- Settings: search engine (6 built in + your own with `%s`), appearance, Firefox add-ons,
  cursor speed, site version, remote buttons.
- On first launch a few intro cards: the engine, Firefox add-ons (with uBlock Origin to install),
  Holt Drop, history, the remote and its buttons. They can be skipped and shown again from
  Settings → About. More add-ons: Settings → Add-ons → addons.mozilla.org.

- Updates from the GitHub releases (Settings → About): a check by hand, and a check once a day
  that can be turned off. A new version shows up on the home screen; the APK for the TV's processor
  is downloaded, its SHA-256 checked, and Android installs it over the old one (the data stays).
  The first time, the TV asks to allow Holt Web to install apps.

Not yet: file downloads.

## Links and text from a phone — via Holt Drop
Sending from a phone is handled by the separate **Holt Drop** service (Quick Share):
- a link from the phone → Holt Drop opens it in Holt Web (Holt Web is registered as a browser, `ACTION_VIEW`);
- text without a link → Holt Drop puts it on the TV's clipboard;
- a photo → opens in a Holt Web tab (Holt Web is registered as an `image/*` viewer); hold OK →
  “Use as home background” makes it the home screen background.

The other way round, “Open on phone (QR)” in the page menus shows the current link as a QR code to open it on a phone.

## Copy and paste
- On a page: hold OK on text → extend the selection with the cursor → “Copy text”.
- Pasting into a page field: hold OK in the field → **Paste**. The built-in extension remembers the
  last field and the caret position in it, so the text lands there even though the menu took focus.
- Address bar and home search: if the clipboard has text, the first suggestion is
  **Paste from clipboard** — it puts the text into the field (edit it, then press Enter).
- Fields in settings: hold OK → Paste.

## Build
1. Open the `holt-web` folder in Android Studio (File → Open) and wait for Gradle Sync —
   it downloads the Android SDK, GeckoView and Compose.
2. Build the APK: **Build → Generate App Bundles or APKs → Build APK(s)**,
   or in a terminal in the project folder:
   ```bash
   ./gradlew assembleRelease
   ```
   Output: one APK per processor in `app/build/outputs/apk/release/`:
   `app-arm64-v8a-release.apk` (most TVs) and `app-armeabi-v7a-release.apk` (32-bit systems)
   (signed with the debug key, which is enough for your own TV).

### Ready-made APK (GitHub Actions)
Every push to `main` builds the APK: Actions → *Build APK* → the run → *Artifacts*.
A `v*` tag (e.g. `git tag v2026.2.0 && git push origin v2026.2.0`) also publishes a GitHub Release with
`holt-web-<version>-arm64-v8a.apk` and `holt-web-<version>-armeabi-v7a.apk`; Holt Web finds its
updates there.

Versions are **year.minor.patch**: `2026.1.0`, `2026.1.1`, `2026.2.0`, then `2027.1.0` in a new year.
Before tagging, raise `versionName` in `app/build.gradle.kts`; the version code follows from it
(2026.1.0 → 20260100).

Every Monday *GeckoView update* checks for a newer Firefox engine. A newer build of the same Firefox
version is released on its own (GeckoView and the patch go up, e.g. 2026.1.0 → 2026.1.1; the first
one in a new year becomes 2027.1.0), and TVs update themselves. A new Firefox version comes as a
pull request with a test APK instead: those sometimes need code changes, so try it on a TV first.
Merging it is the release: *GeckoView release* raises the minor version (2026.1.3 → 2026.2.0),
tags it and publishes it.
It can also be run by hand: Actions → *GeckoView update* → *Run workflow*.

To install new builds over old ones, they all need the same key. Add it as repository secrets
(Settings → Secrets and variables → Actions): `HOLT_KEYSTORE_BASE64` (`base64 -i holt.jks`),
`HOLT_KEYSTORE_PASSWORD`, `HOLT_KEY_ALIAS`, `HOLT_KEY_PASSWORD`. Without them each build is signed
with a new debug key. Locally the same key is used if `HOLT_KEYSTORE` and the other variables are set.

## Install on the TV
Turn on developer options and wireless debugging on the TV; it shows the IP address and port.
```bash
T=<ip:port>   # e.g. 192.168.1.50:5555
adb connect $T
adb -s $T shell getprop ro.product.cpu.abi   # arm64-v8a or armeabi-v7a
adb -s $T install -r app/build/outputs/apk/release/app-arm64-v8a-release.apk
```
The APK is large (~100 MB): it contains the whole Firefox engine. Holt Web appears in the app list
and in Projectivy.

## Remote buttons
| Where | Button | Action |
|---|---|---|
| Site | Arrows | cursor (hold to go faster) |
| Site | OK | click |
| Site | Channel + / − | scroll the page |
| Site | ▲ at the top edge | top bar (◀ ▶ between buttons, ▼ back) |
| Site | hold OK | link menu / text selection / paste |
| Site | ▶ at the right edge | history and likes |
| Site | Back | back in page history; on the first page — home |
| Site | Menu, or hold Back | browser menu |
| Anywhere | any (Settings → Remote buttons) | the assigned action |
| Full-screen video | Back | leave full screen |
| Home | Back | return to the open site |

## Structure
Layers from top to bottom; each one knows only about the layers below it.

- `MainActivity.kt` — just the host: creates `HoltApp`, passes remote buttons to `RemoteKeys`, opens links and pictures from other apps.
- `HoltApp.kt` — the composition root: creates the engine and the controllers and wires them together with events; remote-button actions (`perform`) and the Back button (`back`).
- `input/` — the remote: `CursorController` (cursor, acceleration, clicks, long press, wheel under the cursor), `RemoteKeys` (the order buttons are handled in: button assignment, holding, Back, cursor).
- `state/` — UI state, one controller per topic:
  - `Navigator` — the screen, the panel over it, focus in the top bar, the QR code;
  - `BrowserController` — the open page and tabs, site version, cookies;
  - `Library` — history and likes;
  - `AddonsController` — add-ons, uBlock, add-on buttons and popups;
  - `PageTools` — the long-press menu, text selection, clipboard, zoom;
  - `SharedPictures` — photos from other apps (Holt Drop): copies them to a temporary folder and opens them in a tab;
  - `SessionKeeper` — saves the open tabs and brings them back on the next start;
  - `Updater` — new versions from the GitHub releases: check, download, install (`Relaunch` opens the new version);
  - `SettingsController`, `KeyBindings`, `Toaster` — settings, remote buttons, messages.
- `engine/` — GeckoView without UI: `BrowserEngine` (tabs, navigation, recovery from frozen pages), `Tab` (a tab's state), `PageInput` (scrolling, coordinates, Ctrl+C), `AddonManager`, `PageHelper` (the built-in extension's protocol), `SiteData` (cookies).
- `data/` — `Prefs` (settings, search engines), `Store` (SQLite: history and likes), `KeyMap` (button assignments).
- `ui/` — Compose: `HoltUi` (root), `theme/`, `components/`, `browser/` (top bar, cursor, menu, tabs, address bar, panels), `home/`, `history/`, `settings/`.
- `util/` — `Clip` (clipboard), `hostOf`.
- `assets/helper/` — the built-in extension: text selection with the cursor, page zoom, pasting into a field.

## License
[MIT](LICENSE). The GeckoView engine it's built on is Mozilla's, under the [MPL 2.0](https://www.mozilla.org/MPL/2.0/).

The parts it's built with and their licenses are listed in the app (Settings → About → Open-source
licenses); the texts are in [`app/src/main/assets/licenses`](app/src/main/assets/licenses).
The fonts in `app/src/main/res/font` are under the SIL Open Font License 1.1:
[Geist and Geist Mono](app/src/main/assets/licenses/ofl-geist.txt),
[Instrument Sans](app/src/main/assets/licenses/ofl-instrument-sans.txt).
