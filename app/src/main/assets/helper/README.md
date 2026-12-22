[← Documentation](../../../../README.md)

# Phone, copy & paste

## Links, text and photos from a phone — via Holt Drop
Sending from a phone or computer is handled by the separate [**Holt Drop**](https://github.com/deniserokhinme/holt-drop)
app (Quick Share from Android phones, LocalSend from iPhone, Mac, Windows and Linux). Holt Web can
install, update and open it (Settings → Holt Drop, or the intro's “Send to the TV” card; the
code is in `state/HoltDrop.kt`, downloads through `state/GitHubApk.kt` like Holt Web's own updates):
- a link from the phone → Holt Drop opens it in Holt Web (Holt Web is registered as a browser, `ACTION_VIEW`);
- text without a link → Holt Drop puts it on the TV's clipboard;
- a photo → opens in a Holt Web tab (Holt Web is registered as an `image/*` viewer); hold OK →
  “Use as home background” makes it the home screen background.

The other way round, “Open on phone (QR)” in the page menus shows the current link as a QR code to
open it on a phone.

## Copy
On a page: put the cursor at the start of the text, hold OK → Mode → **Select text** → extend the
selection with the cursor → OK → “Copy text”.
With the phone's Google TV app in the swipe mode: a long press → Mode → Select text, swipe to extend, tap
to finish → “Copy text”.

## Paste
- Into a page field: hold OK in the field → **Paste**. The text lands in the last field you were in,
  at the caret, even though the menu took focus.
- Address bar and home search: if the clipboard has text, the first suggestion is
  **Paste from clipboard** — it puts the text into the field (edit it, then press Enter).
- Fields in settings: hold OK → Paste.

## The built-in extension (this folder)
A WebExtension installed with the app (hidden from the add-ons list), which talks to the app through
the `holtweb` native-messaging port; the app side is
[`engine/PageHelper`](../../java/dev/erokhin/holt/web/engine/PageHelper.kt).

- [`content.js`](content.js) — the top frame of every page: text selection with the cursor, pasting
  into the remembered field and caret, page zoom; passes messages between the app and the other scripts.
- [`video.js`](video.js) — every frame: reports that the page has a video, pauses videos when one goes
  to another player, and plays / pauses / seeks the full-screen video for the remote. For Continue
  watching it reports how far a long video (3 min or more) got, and jumps back there on request.
- [`background.js`](background.js) — finds the video a page plays (files and `.m3u8` / `.mpd`
  playlists) so it can be opened in another player, and sends video commands to every frame.
- [`manifest.json`](manifest.json) — raise `version` whenever the scripts change: the app reinstalls
  the extension only when the version is new.
