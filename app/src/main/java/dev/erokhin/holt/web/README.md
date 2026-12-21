[← Documentation](../../../../../../../README.md)

# Code structure

Layers from top to bottom; each one knows only about the layers below it.

- [`MainActivity.kt`](MainActivity.kt) — just the host: creates `HoltApp`, passes remote buttons to
  `RemoteKeys`, opens links and pictures from other apps.
- [`HoltApp.kt`](HoltApp.kt) — the composition root: creates the engine and the controllers and wires
  them together with events; remote-button actions (`perform`) and the Back button (`back`).
- [`input/`](input/README.md) — the remote: `CursorController` (cursor, acceleration, clicks, long
  press, wheel under the cursor, screen edges), `RemoteKeys` (the order buttons are handled in:
  button assignment, holding, Back, full-screen video, cursor).
- [`state/`](state/README.md) — UI state, one controller per topic:
  - `Navigator` — the screen, the panel over it, focus in the top bar, the QR code;
  - `BrowserController` — the open page and tabs, site version, cookies;
  - `Library` — history and likes;
  - `AddonsController` — add-ons, uBlock, add-on buttons and popups;
  - `PageTools` — the long-press menu, text selection, clipboard, zoom;
  - `VideoControls` — the remote drives a full-screen video (play / pause, seek, back to the cursor);
  - `ExternalPlayer` — hands a page's video to another player app;
  - `SharedPictures` — photos from other apps (Holt Drop): copies them to a temporary folder and opens them in a tab;
  - `SessionKeeper` — saves the open tabs and brings them back on the next start;
  - `Updater` — new versions from the GitHub releases: check, download, install (`Relaunch` opens the new version);
  - `HoltDrop` — the companion app (Quick Share, LocalSend): installed, updated and opened from Settings → Holt Drop and the intro;
  - `GitHubApk` — the latest release of a GitHub repository, downloading its APK (SHA-256 checked) and Android's installer, for both of the above;
  - `SettingsController`, `KeyBindings`, `Toaster` — settings, remote buttons and screen edges, messages.
- `engine/` — GeckoView without UI: `BrowserEngine` (tabs, navigation, recovery from frozen pages),
  `Tab` (a tab's state), `PageInput` (scrolling, coordinates, Ctrl+C), `AddonManager`, `PageHelper`
  (the built-in extension's protocol), `SiteData` (cookies).
- `data/` — `Prefs` (settings, search engines), `Store` (SQLite: history and likes), `KeyMap` (button assignments).
- `i18n/` — the app's languages: `Languages` reads the chosen `assets/i18n/<code>.json` into `Texts`
  (typed classes that mirror the JSON), `Plural` for counts, `with` for `{name}` placeholders. See
  [Languages](#languages) below.
- `ui/` — Compose: `HoltUi` (root), `theme/`, `components/`, `browser/` (top bar, cursor, menu, tabs,
  address bar, panels), `home/`, `history/`, `settings/`.
- `util/` — `Clip` (clipboard), `hostOf`.
- [`assets/helper/`](../../../../../assets/helper/README.md) — the built-in extension.

## Languages

Every text on screen comes from `assets/i18n/`: one JSON file per language (`en.json`, `de.json`,
`pl.json`), the list of languages is the list of files. On start and on every change `Languages`
reads the chosen file over `en.json` (a key a language lacks is English) into a `Texts` object;
the UI gets it with `texts()` (`LocalTexts`, provided in `HoltUi`), controllers through
`Toaster.texts` (`toasts.show { history.likeAdded }`). Switching redraws everything at once, and
sites are asked for the same language (Accept-Language).

No language chosen (the default) follows the TV's language when there's a file for it, otherwise
English. The choice is in Settings → Language and on the intro's first card.

- **A new text**: a field in `Texts.kt` and the same key in `en.json`, then in the other files
  (`LanguagesTest` fails while a file lacks a key or has an extra one).
- **A new language**: copy `en.json` to `<code>.json` (`fr.json`), set `_meta.code` and `_meta.name`
  (the language's own name, "Français") and translate the values. Nothing else to change.
- Placeholders are `{name}`: `s.page.zoom.with("percent" to 120)`. Counts are objects with the
  language's plural forms (`one`, `few`, `many`, `other`; `{n}` is the number): `s.history.pages.count(5)`.
