<p align="center">
  <img src="app/src/main/res/drawable-nodpi/banner_img.png" alt="Holt Web" width="480">
</p>

<p align="center">
  <a href="https://github.com/deniserokhinme/holt-web/releases/latest"><b>Download</b></a> ·
  <a href="app/README.md"><b>Documentation</b></a> ·
  <a href="app/src/main/java/dev/erokhin/holt/web/input/README.md">Remote buttons</a> ·
  <a href="app/README.md#build">Build</a> ·
  <a href="#donations">Donations</a> ·
  <a href="https://alternativeto.net/software/holt-web/about/">Like it on AlternativeTo</a>
</p>

# Holt Web — a TV browser on Firefox's engine

A browser for Android TV / Google TV, made for the remote: a cursor, a top bar, Firefox add-ons
(uBlock Origin and the rest), and history that stays on the TV. Built on GeckoView, the engine of
Firefox for Android, with the UI in Jetpack Compose.

## Features
- **A cursor for the remote**: short presses for precision, holding accelerates, the page scrolls at
  the edges. Works with the Google TV app on a phone too (swipe to move, tap to click).
- **Full sites**: desktop versions by default, tabs, video and full screen.
- **Zoom and text size**: each site remembers its zoom; a default zoom and text size for the rest;
  a zoom mode on a remote button (the arrows zoom).
- **Downloads** like in any browser: files go to the TV's Download folder and show up on the
  Downloads screen, where OK hands them to Android (it asks with which app); the button next to
  each deletes it.
- **Videos in full screen**: OK plays and pauses, ◀ ▶ seek 10 s, ▲ ▼ bring the cursor back for the
  player's own settings (quality, subtitles).
- **Firefox add-ons** from addons.mozilla.org; uBlock Origin is offered on first launch.
- **History and likes** by day, with search and filters; or don't keep history at all.
- **Hold OK for a menu**, like a right click: link, image or page actions, paste, and the modes
  (scroll, select text, zoom, video controls).
- **The screen edges can do things**: ◀ / ▶ pushed against an edge can open the menu, history and
  likes, or anything else you choose (nothing out of the box).
- **Any remote button** can be given another action, short press or hold.
- **Copy and paste** with the remote: select text with the cursor, paste into page fields.
- **From a phone or computer** via [Holt Drop](#holt-drop) (Quick Share, LocalSend): links open in
  Holt Web, photos can become the home background. Holt Web installs Holt Drop for you.
- **English, German and Polish**: the TV's language by default; sites get the same language.
- **Themes, fonts, cursor speed and size**, a home background, and a Christmas vibe with snow (from December 1 to January 7).
- **Picks up where you left off**: the last session's tabs come back on start (if you want).
- **Updates itself** from the GitHub releases.

More: [everything it does](app/src/main/java/dev/erokhin/holt/web/state/README.md) ·
[remote buttons](app/src/main/java/dev/erokhin/holt/web/input/README.md) ·
[phone, copy & paste](app/src/main/assets/helper/README.md)

## Screenshots

<table>
  <tr>
    <td width="50%"><img src="docs/screenshots/home.png" alt="Home screen"></td>
    <td width="50%"><img src="docs/screenshots/browsing.png" alt="A site with the cursor"></td>
  </tr>
  <tr>
    <td>Home: search, likes, recent sites (with the Christmas vibe on)</td>
    <td>A site in its desktop version, the cursor and the top bar</td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/menu.png" alt="Browser menu"></td>
    <td><img src="docs/screenshots/history.png" alt="History"></td>
  </tr>
  <tr>
    <td>The browser menu</td>
    <td>History by day, with search and filters</td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/settings-appearance.png" alt="Appearance settings"></td>
    <td><img src="docs/screenshots/settings-remote.png" alt="Remote buttons"></td>
  </tr>
  <tr>
    <td>Themes, fonts, text size, page zoom, home background</td>
    <td>Any remote button can do something else</td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/intro-holt-drop.png" alt="Holt Drop card in the intro"></td>
    <td><img src="docs/screenshots/zoom.png" alt="Zoom mode"></td>
  </tr>
  <tr>
    <td>The intro on first launch: links from a phone with Holt Drop</td>
    <td>Zoom mode: ▲ ▶ bigger, ▼ ◀ smaller, each site keeps its zoom</td>
  </tr>
</table>

## Holt Drop
[Holt Drop](https://github.com/deniserokhinme/holt-drop) is a companion app that receives on the TV:
- **Quick Share** from any Android phone: Share → Quick Share → the TV, nothing to install on the phone;
- **LocalSend** from an iPhone, a Mac, Windows or Linux, with the free
  [LocalSend](https://localsend.org) app on that device.

With Holt Web on the TV:
- a link opens in Holt Web (normal tab, incognito, or ask each time);
- text lands on the TV's clipboard, ready to paste into a page;
- a photo opens in a tab, and holding OK makes it the home background.

Holt Web installs it for you: on the intro's “Send to the TV” card, or in Settings → Holt Drop
(which also updates and opens it). Android asks to confirm the install. Holt Drop works on its own
too. More in [phone, copy & paste](app/src/main/assets/helper/README.md).

## Install
### On the TV, with the remote
1. Install **Downloader** (by AFTVnews) from the TV's app store (Google Play, or the Amazon
   Appstore on a Fire TV).
2. Open it and enter the code **6970930** ([aftv.news/6970930](https://aftv.news/6970930)). It
   downloads the latest Holt Web.
3. Android asks whether Downloader may install apps: allow it, then Install.

Holt Web appears in the app list. Later versions install themselves from Settings → About
(on 64-bit TVs the first update also moves it to the 64-bit APK).

The code leads to
[`holt-web-tv.apk`](https://github.com/deniserokhinme/holt-web/releases/latest/download/holt-web-tv.apk)
of the latest release: the 32-bit ARM APK, which runs on every ARM TV.

### From a computer
1. Download the APK from the [latest release](https://github.com/deniserokhinme/holt-web/releases/latest):
   `…-arm64-v8a.apk` for most TVs, `…-armeabi-v7a.apk` for 32-bit ones.
2. Turn on developer options and wireless debugging on the TV (it shows the IP address and
   port), then:
   ```bash
   T=<ip:port>   # e.g. 192.168.1.50:5555
   adb connect $T
   adb -s $T shell getprop ro.product.cpu.abi   # arm64-v8a or armeabi-v7a
   adb -s $T install -r holt-web-<version>-arm64-v8a.apk
   ```
3. Holt Web appears in the app list. Later versions install themselves from Settings → About.

The APK is large (~100 MB): it contains the whole Firefox engine.

To build it yourself, see [Build](app/README.md#build).

## Donations
I don't ask for any money: I made Holt Web for myself in the first place, and it stays free.
If you'd like to donate anyway, please give the money to your local animal shelter instead.

## License
[MIT](LICENSE). The GeckoView engine is Mozilla's, under the [MPL 2.0](https://www.mozilla.org/MPL/2.0/).
Other parts and fonts: see [Licenses](app/README.md#licenses).
