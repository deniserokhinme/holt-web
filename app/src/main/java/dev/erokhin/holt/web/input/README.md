[← Documentation](../../../../../../../../README.md)

# Remote buttons

The code here: [`InputManager`](InputManager.kt) (where every key and controller motion comes in:
one [`Remote`](Remote.kt) per device), [`KeyRouter`](KeyRouter.kt) (who gets a key, in this order:
assigning a button, buttons with actions, Back, the cursor's mode that's on, a full-screen video,
the cursor) and [`CursorController`](../state/CursorController.kt) (the cursor, acceleration, clicks, long
press, the wheel under the cursor, screen edges).

```
MainActivity → InputManager: map device → Remote (made on its first event)
                 Remote.read: the key in the app's terms (an echo dropped, a controller's A as OK)
               → KeyRouter: settings, assigned buttons, Back, modes, …
               → Remote.translate: the press as a gesture → CursorController
```

The devices: `TvRemote` (a remote or a keyboard: buttons are held), `PhoneRemote` (a phone app:
only taps, so streaks and a two-tap long press), `GamepadRemote` (a remote's buttons, A and B as OK
and Back, plus sticks). A device not known yet is a `TvRemote` until state/Controllers learns or is
told what it is; then its object is replaced. Two people can press at once: each device keeps its
own presses, but they share the one cursor.

The cursor is the main state on a page; scroll, select text, zoom and video controls are temporary
modes over it ([`state/Modes`](../state/Modes.kt), the four in
[`state/CursorModes`](../state/CursorModes.kt)). One at a time; each takes its own keys first and
leaves the rest to the cursor, and Back always leads back to the cursor (the common part is in
`CursorMode`, a mode only says what its keys do).

A press belongs to whoever took its key-down: its repeats and key-up go the same way, even if a menu
or the address bar opened meanwhile (`KeyRouter.onKey`; kept per device, so the same button on two remotes is two presses). The UI
never gets half a press.

The cursor doesn't read key codes itself: each device (a remote, a phone app, a keyboard) has its
own [`Remote`](Remote.kt) object, which turns its presses into gestures (an arrow, OK, a phone's
long press) and keeps everything about how that device presses: a phone app's two taps a second
apart become a long press, its quick taps in a row a speed ([`TapStreak`](TapStreak.kt)), and its
buttons with an action for holding are timed by its own [`KeyHold`](KeyHold.kt). Two devices used
at once don't mix up each other's presses. All the timings are in [`util/Timing`](../util/Timing.kt).

## On a site
| Button | Action |
|---|---|
| Arrows | move the cursor: a short press moves a little, holding accelerates |
| OK | click |
| Hold OK | the menu (see below): link / image / page actions, paste into a field, modes |
| Channel + / − | scroll the page |
| ▲ at the top edge | top bar (◀ ▶ between buttons, ▼ back to the page) |
| ◀ / ▶ at the side edges | nothing until chosen (see Screen edges) |
| Back | back in page history; on the first page — home |
| Menu, or hold Back | browser menu |

At the top and bottom edges the cursor scrolls the page. After a few seconds without moving, the
cursor hides; any arrow brings it back.

**The long-press menu** (a right click): OK held for 0.4 s on the page is a long press, and the
menu opens a moment later (0.2 s, for the page to say what's under the cursor), usually with OK
still held; letting it go then does nothing more. Another button (Back, say; not the arrows or
sound) pressed while OK is held, before the menu opens: no menu, neither ours nor the page's.
In the menu ▲ on the first row goes to the last one and ▼ on the bottom row back to the first. On top is what is under the cursor — a link, an image, a video, a
field (paste) — or, on plain text and empty space, the page itself (copy its address). At the
bottom is a Mode row: Scroll, Select text (from the cursor), Zoom, and Video controls on a page
with a video. Not over the top bar, another panel or a dialog, and not in an add-on's popup (a
long press there is the popup's own). On plain text the page may still mark the word under the
cursor, but nothing more: Mode → Select text starts selecting, from that word. A mouse's right
click on a link or an image opens the same menu. The page's own long press is set to the same
0.4 s, so a press is long for both or for neither: practically never a click on a link plus a
menu (only a release within a few ms of 0.4 s could fall between the two).
(Code: [`state/LongPress`](../state/LongPress.kt) decides what belongs to a long press,
[`state/PageTools`](../state/PageTools.kt) opens the menu, `ui/browser/ContextMenu.kt` draws it,
[`state/Modes`](../state/Modes.kt) turns the modes on, [`state/CursorModes`](../state/CursorModes.kt) is what each does.)

**A remote's echo**: a TCL remote sends a short OK of its own ~200 ms after a long one ends.
[`OkEcho`](OkEcho.kt) (in `TvRemote`) drops it before anything sees it, or it would click on the menu the
long press just opened.

## Screen edges
Out of the box the side edges do nothing. Near an edge that does something, a handle appears on it with a hint, e.g. “Press ◀ again for the
menu”. What each edge does is chosen in Settings → Remote buttons → Screen edges: the menu, history
& likes, back, forward, tabs, the top bar, home, or nothing.

The side panels close towards their edge: ◀ closes history & likes, ▶ closes the menu.

## Full-screen videos
| Button | Action |
|---|---|
| OK, Play/Pause | play / pause |
| ◀ ▶, Rewind / Fast forward | seek 5 s back / forward; held (or tapped on and on from a phone), the time to go to runs on at the top, a step every 0.35 s by round marks (10 s, 15 s, 30 s, 45 s, 1, 1.5, 2, 3, 4, 6, 8, 12 min, then 4 min more each; a long film's step grows on to about a 16th of it, so it's crossed in ~10 s), with a bar along all the video at the bottom, while the video pauses, and it goes to that very time and plays on once let go (a phone's taps: once they stop), as on YouTube. The arrow is the way being pressed, the sum how far it goes in all. Letting go, or the other way, starts over at 5 s, to correct by: quick taps in a row (less than 0.4 s apart) grow gently, 5 s three times, 10 s, 15 s, then 30 s each; the top shows how far it goes in all. An IR remote's hold that comes in pieces (~45 ms gaps) stays one hold |
| ▲ ▼ | the cursor, for the player's own buttons: quality, subtitles, speed |
| Back | leave full screen |

A hint shows when a video goes full screen, and what happened (paused, the time after a seek) shows
at the top for a moment. After ▲ ▼ the cursor works as usual; leave it for a few seconds and it hides,
and OK and ◀ ▶ control the video again. If the full-screen player has no video that can be reached,
the cursor stays.

**Video controls** do the same without full screen, e.g. to skip an ad that covers the player's own
buttons: Menu → Video controls, hold OK on the video → Video controls, or a button given
“Cursor / video controls” in Settings → Remote buttons. They drive the biggest video on screen,
one that plays first (an ad, even in its own frame). ▲ ▼, Back or the same button give the cursor
back; in full screen that button switches between the video and the cursor.
(Code: [`state/VideoControls`](../state/VideoControls.kt), and the
[built-in extension](../../../../../../assets/helper/README.md) finds the video.)

## Your own buttons
Settings → Remote buttons: any button can be given an action, for a short press and for holding it.
Choose the action, then press the button. In the address bar, letters and digits stay letters and
digits.

Some buttons are the TV's. If the TV opens something of its own right after the press (Input, the
assistant), the button isn't assigned (or the assignment is undone) and the next press is awaited.
Buttons the TV keeps entirely never reach the browser: after a few seconds without a press, a hint
says so.

**Zoom**: Zoom in / Zoom out step the page by 10 % (hold to keep going).
**Zoom mode** shows “− 90 % +” at the top and what the buttons do at the bottom: ▲ ▶ bigger,
▼ ◀ smaller, OK, Back or the same button leave. On a remote none of them has a button until you
give it one (a game controller's LT / RT zoom out / in); zoom mode is also in the menu
(Zoom) and the long-press menu.
(Code: [`state/PageTools`](../state/PageTools.kt), [`data/SiteZooms`](../data/SiteZooms.kt).)

## Remote or phone?
On a remote, quick presses are small steps for aiming and holding speeds up; a phone app can't hold,
so its quick taps and swipes speed the cursor up. Its first four quick taps in a row are still
single steps, each a little bigger (aiming at a link takes 2–5 uneven taps, and a glide would carry
the cursor past it); from the fifth (a held arrow sends one every ~350 ms) the cursor glides.
Which one a device is, Holt Web mostly tells by itself on its first press:
- the Google TV remote service (the phone app, and other apps on its protocol, a virtual device
  of Google's) is a phone;
- a device of its own (Bluetooth, infrared, USB) whose button was pressed for a normal while, not
  instantly, is a remote.

Only the rest (keys sent by software, an unknown device that taps instantly) is asked about, with
the likely answer picked. Settings → Remote buttons → Remotes and phones changes or forgets it.
(Code: [`state/Controllers`](../state/Controllers.kt).)

## The phone as a remote
The Google TV app on a phone works as a remote:
- in the button mode, like the remote above;
- in the swipe mode, swipes move the cursor and a tap clicks; a long press opens the menu, where
  Mode → Select text starts selecting at the cursor: swipes extend it and a tap finishes it. In the
  top bar, swipes move between buttons.

## A game controller
An Xbox controller (or any other) works with no setup:

| Button | Action |
|---|---|
| A / B | OK / Back, everywhere |
| D-pad | arrows |
| left stick | on a site, moves the cursor smoothly (the further, the faster); elsewhere, arrows |
| right stick | on a site, scrolls |
| ☰ (Start) | browser menu |
| LB / RB | page up / down |
| LT / RT | zoom out / in |
| X / Y | address / tabs |

Everything but A, B and the sticks can be reassigned, like a remote's buttons.
(Code: [`Gamepad`](Gamepad.kt), `GamepadRemote`, `KeyRouter.onMotion`.)

## Elsewhere
| Where | Button | Action |
|---|---|---|
| Home | Back | return to the open site |
| Panels and menus | Back | close |
| Settings fields | hold OK | paste |
