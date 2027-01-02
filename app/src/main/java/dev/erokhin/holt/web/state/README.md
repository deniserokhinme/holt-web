[← Documentation](../../../../../../../../README.md)

# Features

What the browser does. The state behind each part lives in this folder, one controller per topic
(see [Code structure](../README.md)).

## Home screen
Search or address, likes, recent sites, and the History and Settings buttons.
Back on the home screen returns to the open site.

## Sites
- Desktop versions of sites by default; a tab can switch to the mobile one in Site settings.
- Video and full screen ([remote buttons in full screen](../input/README.md#full-screen-videos)).
- Page zoom (50–200 %): Zoom in / out remote buttons, or zoom mode (Menu → Zoom, the long-press
  menu, or a remote button: ▲ ▶ bigger, ▼ ◀ smaller, OK or Back leave). Each site keeps its zoom
  across restarts; the rest get the default page zoom (Settings → Appearance), and Site settings
  takes a zoomed site back to it. Which sites were zoomed counts as
  history: kept in the app's settings (not cookies), only while history is saved, cleared with the
  whole history; incognito zooms last until the incognito tabs close. Quick OK presses don't zoom the page
  (the engine's double-tap zoom is off).
- Tabs: links that open a new window open a new tab; the tabs button shows all of them.
- Downloads: a link to a file the engine doesn't show itself (an APK, an archive, …) downloads it,
  so does “Download link” / “Save image” in the long-press menu or on a right click with a mouse
  (with the site's cookies, incognito stays incognito). Files go to the TV's Download folder (Android 8 and 9: Holt Web's own one).
  A download opens the Downloads screen (also in the menu, and the ⬇ button on the home screen):
  its progress, then the file with the focus on it. OK hands a file to Android, which asks with
  which app (an APK: its installer; with no app for the type, the TV's own Downloads view if it has
  one). Nothing opens by itself, since a site can start a download without being asked. The button
  next to a row (▶, then OK) deletes the file or cancels the download. Back returns to the site, and
  a corner card keeps showing the progress. Over a film, a dialog or while typing the screen doesn't
  switch; the card shows it. A tab opened just for the file closes.

## Top bar
Back, home, reload, site info, address, pinned add-ons, tabs, history, like, menu.
Reached with ▲ at the top of a page; ◀ ▶ move between buttons, ▼ goes back to the page.
Hidden in full screen.

## Menu
Opened with the Menu button on the remote, by holding Back, with ☰ in the top bar, or with a
screen edge set to it. Back / forward / reload / like on top; then the video items when the page
has a video, address, home, tabs, new and incognito tabs, history & likes (the quick panel), zoom
(zoom mode), site settings, downloads, add-ons, settings and exit. Back or ▶ closes it.

## History and likes
- The quick panel: the yellow button, or a screen edge set to it (Back or ◀ closes it).
- The full history by day, and the likes in the other tab, with search; like or delete entries,
  clear history. A site's cookies are cleared in its Site settings, all of them in Settings →
  Sites & data (both take a second press).
- Saving history can be turned off (Settings → Sites & data), which also clears what's there.
- Incognito tabs (menu, the tab list): nothing goes to history, they aren't kept for the next start,
  and their cookies and cache go once they close. Links from them open incognito too.
- Links from other apps (Holt Drop) open in a normal tab, incognito, or ask each time (with “Don't
  ask again”); Settings → Sites & data.
- Clear automatically (Settings → Sites & data, or the Clear history window): when Holt Web
  closes, or visits older than a day, 7 or 30 days. Hidden while history isn't saved.
- Continue watching ([`Watching`](Watching.kt)): where a long video (3 min or more) stopped, per
  page address. When it starts again from earlier, “Continue from 23:41?” — OK jumps there; the
  unfinished ones lead the home screen's History row (opening one jumps right away). Not in
  incognito; part of the history, so it's off and hidden while history isn't saved.

## On start
The home screen, or the last session with all its tabs and their back / forward history
(Settings → Sites & data → When Holt Web starts).

## Add-ons
Firefox add-ons from addons.mozilla.org (Settings → Add-ons → addons.mozilla.org). uBlock Origin and
Show my Password (a local password manager) are offered on first launch. Add-on buttons can be pinned to the top bar; their popups open over the whole screen
and work with the cursor; Back closes them.

## Settings
- Search engine: 6 built in, or your own with `%s`.
- Language: English, German or Polish, or the TV's own (the default); sites get the same one.
- Appearance: themes, fonts, text size on sites (50–150 %), the default page zoom, home background,
  and the Christmas vibe (December 1 to January 7, unless turned off) — snow falls on the home screen
  and piles up on the cards; lumps break off the full drifts, roll to the bottom and build a snowman.
- Cursor: speed and size.
- Remote buttons and screen edges: see [Remote buttons](../input/README.md).
- Site version, and Sites & data: history, cookies, what opens on start.
- Holt Drop ([`HoltDrop`](HoltDrop.kt)): the companion app that receives from phones and computers
  (Quick Share, LocalSend). Installed straight from its GitHub releases (Android asks to confirm),
  updated when there's a newer one, and opened from here.

## Intro
On first launch a few cards: the language (switches at once), the engine, Firefox add-ons (with uBlock Origin and Show my Password to install), Holt Drop (with an Install button),
history, the remote and its buttons. They can be skipped, and shown again from Settings → About.

## Updates
From the GitHub releases (Settings → About): a check by hand, and a check once a day that can be
turned off. A new version shows up on the home screen; the APK for the TV's processor is downloaded,
its SHA-256 checked, and Android installs it over the old one (the data stays). The first time, the
TV asks to allow Holt Web to install apps.
