[← Documentation](../../../../../../../README.md)

# Code structure

Layers from top to bottom; each one knows only about the layers below it.

- [`MainActivity.kt`](MainActivity.kt) — just the host: creates `HoltApp`, passes keys and controller
  motion to `InputManager`, opens links and pictures from other apps.
- [`HoltApp.kt`](HoltApp.kt) — the composition root: creates the engine and the controllers and wires
  them together with events; remote-button actions (`perform`) and the Back button (`back`).
- [`input/`](input/README.md) — the remote: `InputManager` (one `Remote` per device: remote,
  phone app, controller; each reads its own presses), `KeyRouter` (who gets a key: button
  assignment, holding, Back, modes, full-screen video, cursor).
- [`state/`](state/README.md) — UI state, one controller per topic:
  - `CursorController` — the cursor on the page (acceleration, clicks, long press, wheel under the
    cursor, screen edges; `PagePointer` does it to the page); the devices drive it through
    `CursorSource` (their streaks and sticks), the modes over it are `Modes` / `CursorModes`;
  - `Navigator` — the screen and the stack of layers over it (panels, the top bar, dialogs): the top
    one has the keys, Back takes it off, the one under it gets its focus back (`ui/components/LayerFocus`);
  - `BrowserController` — the open page and tabs, site version, cookies;
  - `Library` — history and likes;
  - `AddonsController` — add-ons, uBlock, add-on buttons and popups;
  - `PageTools` — the long-press menu, text selection, clipboard, zoom;
  - `VideoControls` — the remote drives a full-screen video (play / pause, back to the cursor, what's shown at the top);
    `VideoSeek` — seeking with ◀ ▶ (held like YouTube's, quick taps, a phone's taps, an IR remote's broken-up hold);
  - `ExternalPlayer` — hands a page's video to another player app;
  - `SharedPictures` — photos from other apps (Holt Drop): copies them to a temporary folder and opens them in a tab;
  - `SessionKeeper` — saves the open tabs and brings them back on the next start;
  - `Updater` — new versions from the GitHub releases: check, download, install (`Relaunch` opens the new version);
  - `HoltDrop` — the companion app (Quick Share, LocalSend): installed, updated and opened from Settings → Holt Drop and the intro;
  - `GitHubApk` — the latest release of a GitHub repository, downloading its APK (SHA-256 checked) and Android's installer, for both of the above;
  - `Downloads` — files from sites into the TV's Download folder (`data/DownloadFiles`, file names and types from the headers in `data/DownloadNames`), the Downloads screen, opening a file with the app Android offers;
  - `SettingsController`, `KeyBindings`, `Toaster` — settings (the theme as ids: `ui/theme` makes the colors), remote buttons and screen edges, messages.
- `engine/` — GeckoView without UI: `BrowserEngine` (tabs, navigation, recovery from frozen pages),
  `Tab` (a tab's state), `PageInput` (scrolling, coordinates, Ctrl+C), `AddonManager`, `PageHelper`
  (the built-in extension's protocol), `SiteData` (cookies).
- `data/` — `Prefs` (settings, search engines), `Store` (SQLite: history and likes), `KeyMap` (button assignments),
  `DownloadFiles` (the Download folder: MediaStore on Android 10+, the app's own folder before).
- `i18n/` — the app's languages: `Languages` (the chosen one's `Resources`), helpers for Compose
  (`resources()`, `appLocale()`) and remote-action names. See [Languages](#languages) below.
- `ui/` — Compose: `HoltUi` (root), `theme/`, `components/`, `browser/` (top bar, cursor, menu, tabs,
  address bar, panels), `home/`, `history/`, `downloads/`, `settings/`.
- `util/` — `Clip` (clipboard), `hostOf`, `Press` (a key press as a plain value), `Timing` (every
  timing of the remote's buttons).
- [`assets/helper/`](../../../../../assets/helper/README.md) — the built-in extension.

## Languages

Every text on screen is a standard string resource: `res/values/strings.xml` (English, also the
fallback), `values-de`, `values-pl`. The language is chosen in the app, not by the TV, so
`Languages` keeps `Resources` for the chosen locale (`createConfigurationContext`), and `HoltUi`
provides a `LocalContext` with them: the UI just uses `stringResource(R.string.…)` and
`pluralStringResource`, controllers `toasts.show(R.string.…)` or `languages.resources`. Switching
redraws everything at once, no restart, and sites are asked for the same language (Accept-Language).

No language chosen (the default) follows the TV's language when the app has it, otherwise
English. The choice is in Settings → Language and on the intro's first card.

- **A new text**: a `<string>` in `values/strings.xml`, then the same name in the other languages
  (`LanguagesTest` fails while one lacks a name, has an extra one, or takes other arguments).
  Names follow the screen and the thing: `settings_cursor_size`.
- **A new language**: a `values-<code>/strings.xml` with every name translated, and the code in
  `Languages.CODES`. Its name in the list is the system's ("Français").
- Arguments are positional so a translation can reorder them (`%1$s`, `%2$s`); counts are
  `<plurals>` with the language's forms (`one`, `few`, `many`, `other`). A literal `%` is `%%`.
  Strings with double spaces are quoted so they're kept.
