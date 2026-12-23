[← Documentation](../../../../../../../../README.md)

# Remote buttons

The code here: [`CursorController`](CursorController.kt) (the cursor, acceleration, clicks, long press,
the wheel under the cursor, screen edges) and [`RemoteKeys`](RemoteKeys.kt) (the order buttons are
handled in: assigning a button, holding, Back, a full-screen video, the cursor).

The cursor doesn't read key codes itself: each device's presses go through its own
[`GestureSource`](Gestures.kt), which turns them into gestures (an arrow, OK, a phone's long press).
A remote's presses are what they are; a phone app's two taps a second apart become a long press.
Holding a button with an action for holding is [`KeyHold`](KeyHold.kt).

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
[`state/Modes`](../state/Modes.kt) turns the modes on.)

**A remote's echo**: a TCL remote sends a short OK of its own ~200 ms after a long one ends.
[`OkEcho`](OkEcho.kt) drops it before anything sees it, or it would click on the menu the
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
| ◀ ▶, Rewind / Fast forward | seek 10 s back / forward (hold to keep going) |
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
so its quick taps and swipes speed the cursor up. Which one a device is, Holt Web mostly tells by
itself on its first press:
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
(Code: [`Gamepad`](Gamepad.kt), `RemoteKeys.onMotion`.)

## Elsewhere
| Where | Button | Action |
|---|---|---|
| Home | Back | return to the open site |
| Panels and menus | Back | close |
| Settings fields | hold OK | paste |
