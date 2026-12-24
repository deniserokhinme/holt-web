package dev.erokhin.holt.web.input

import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.state.Overlay
import dev.erokhin.holt.web.util.isOkKey

/**
 * Decides who gets a key, once its device has read it (see [InputManager]), in this order: assigning a button in settings, the "what is this device?"
 * question, buttons assigned to actions (short or held), Back, and the page: the cursor's mode that's
 * on (zoom, video, scroll, select; see state/Modes), "Continue from …?", a full-screen video, and the
 * cursor. Whatever is left goes to the focused UI.
 *
 * A press belongs to whoever took its key-down: its repeats and key-up go the same way, even if
 * something opened meanwhile (the long-press menu, the address bar from an assigned button). So
 * the UI never gets half a press, and neither do we.
 */
class KeyRouter(private val app: HoltApp, private val onExit: () -> Unit) : InputManager.Router {
    private val cursor get() = app.cursor
    private val nav get() = app.nav

    /**
     * Returns true if the key was used; false lets the UI (Compose focus) have it. Who took a
     * press is kept on its device ([Remote.owners]): the same button on two remotes is two presses.
     */
    override fun onKey(event: KeyEvent, from: Remote): Boolean {
        val code = event.keyCode
        val down = event.action == KeyEvent.ACTION_DOWN
        val owners = from.owners
        if (down && event.repeatCount == 0) {
            val ours = route(event, from, owned = false)
            owners[code] = ours
            return ours
        }
        // A press that started before we saw it (before the app had the focus): judged as it comes.
        val ours = (if (down) owners[code] else owners.remove(code)) ?: return route(event, from, owned = false)
        if (!ours) return false
        route(event, from, owned = true)
        return true
    }

    /**
     * One key event to whoever takes it. [owned]: the rest of a press whose key-down we took — it
     * goes to the same place even if what's on screen changed since.
     */
    private fun route(event: KeyEvent, from: Remote, owned: Boolean): Boolean {
        val code = event.keyCode
        val down = event.action == KeyEvent.ACTION_DOWN

        if (app.keys.capturing != null) {
            capture(event)
            return true
        }
        // The rest of a press that was just assigned to holding (its repeats, its key-up) does
        // nothing: it was the assigning. Cut off by the TV, it was the TV's button after all.
        if (code == assignedHold) {
            if (!down) {
                assignedHold = -1
                if (event.isCanceled) capture(event)
            }
            return true
        }

        // "What is this device?": its buttons answer it. Checked before observing, so the key-up
        // that brings the question up still reaches the cursor (or it would keep moving).
        val asking = app.controllers.asking != null
        app.controllers.observe(event)
        if (asking && !owned) {
            if (code == KeyEvent.KEYCODE_BACK) {
                if (!down) back()
                return true
            }
            return false
        }

        // Another button before the long-press menu opened (Back while OK is held): no menu.
        if (down && event.repeatCount == 0 && !isOkKey(code) && code !in KEEP_LONG_PRESS) app.page.cancelPendingMenu()

        if (assigned(event, from, owned)) return true

        if (code == KeyEvent.KEYCODE_BACK) {
            if (!down) back()
            return true
        }

        if (owned || cursorHasKeys()) {
            val press = Press.of(event)
            // The temporary mode that's on takes its keys first: zoom, video controls, scroll, select.
            if (app.modes.onKey(press)) return true
            if (app.modes.current == null) {
                // "Continue from …?" takes OK while it's up.
                if (nav.overlay == Overlay.NONE && app.watching.onKey(press)) return true
                // A full-screen video takes OK and ◀ ▶ (▲ ▼ give them back to the cursor).
                if (app.video.onKey(press)) return true
            }
            // The cursor gets the press as its device reads it.
            val g = from.translate(press, cursor.x, cursor.y) ?: return false
            cursor.onGesture(g, from)
            return true
        }
        return false
    }

    // --- Game controllers' sticks, D-pad and triggers (see Gamepad) ---

    /**
     * A controller moved a stick, the D-pad or a trigger. On a page the sticks drive the cursor
     * and the D-pad is its arrows; elsewhere (false) Android turns both into arrows itself. The
     * triggers are buttons anywhere. Keys made here go to [send], the way every key comes in.
     */
    override fun onMotion(event: MotionEvent, from: GamepadRemote, send: (KeyEvent) -> Unit): Boolean {
        val axisDownAt = from.axisDownAt
        val a = Axes(
            x = event.getAxisValue(MotionEvent.AXIS_X), y = event.getAxisValue(MotionEvent.AXIS_Y),
            z = event.getAxisValue(MotionEvent.AXIS_Z), rz = event.getAxisValue(MotionEvent.AXIS_RZ),
            hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X), hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y),
            lt = maxOf(event.getAxisValue(MotionEvent.AXIS_LTRIGGER), event.getAxisValue(MotionEvent.AXIS_BRAKE)),
            rt = maxOf(event.getAxisValue(MotionEvent.AXIS_RTRIGGER), event.getAxisValue(MotionEvent.AXIS_GAS)),
        )
        val page = cursorHasKeys() && app.keys.capturing == null
        val triggerKeys = event.device?.hasKeys(KeyEvent.KEYCODE_BUTTON_L2)?.firstOrNull() == true
        for ((code, down) in from.axisKeys.update(a, dpad = page, triggers = !triggerKeys)) {
            val now = event.eventTime
            val downAt = if (down) now.also { axisDownAt[code] = it } else axisDownAt.remove(code) ?: now
            send(
                KeyEvent(
                    downAt, now, if (down) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, code, 0, 0, event.deviceId, 0, 0,
                    InputDevice.SOURCE_GAMEPAD,
                ),
            )
        }
        if (!page) {
            from.stop()
            return false
        }
        cursor.onGesture(Gesture.Stick(Gamepad.curve(a.x), Gamepad.curve(a.y), scroll = false), from)
        cursor.onGesture(Gesture.Stick(Gamepad.curve(a.z), Gamepad.curve(a.rz), scroll = true), from)
        // At rest it goes on to Android too: if it made arrows of the sticks before (in a menu),
        // this lets them go.
        return !a.centered
    }

    /** The cursor drives the page: browser on screen, no panel but an add-on popup, top bar not focused. */
    private fun cursorHasKeys(): Boolean =
        nav.browsing && !app.welcomeShown && app.engine.stall == null && !nav.showImagePicker && nav.qr == null && !nav.barFocus &&
            nav.openLink == null &&
            (nav.overlay == Overlay.NONE || nav.overlay == Overlay.POPUP)

    private fun back() {
        if (!app.back()) onExit()
    }

    // --- Assigned buttons ---

    /**
     * Runs what a button is assigned to. Keys with a "hold" action wait to see how long they're
     * pressed. [owned]: the rest of a press we took (it finishes here, whatever opened meanwhile).
     */
    private fun assigned(event: KeyEvent, from: Remote, owned: Boolean): Boolean {
        val code = event.keyCode
        val map = app.keys.map
        val short = map.actionFor(code, hold = false)
        val hasHold = map.hasHold(code)
        if (short == null && !hasHold) return false
        // While typing, letters and digits stay letters and digits.
        if (nav.overlay == Overlay.ADDRESS && code != KeyEvent.KEYCODE_BACK && !owned) return false

        val down = event.action == KeyEvent.ACTION_DOWN
        // Each device times its own held buttons.
        val hold = from.hold
        if (!hasHold) {
            // Page up / down repeat while held; everything else fires once.
            if (down && (event.repeatCount == 0 || short!!.repeats)) app.perform(short!!, repeat = event.repeatCount > 0)
            return true
        }
        if (down) {
            if (hold.down(code, event.repeatCount, event.eventTime)) map.actionFor(code, hold = true)?.let(app::perform)
            return true
        }
        // Two buttons held at once are each judged by their own press (see KeyHold.release).
        when (hold.release(code, event.eventTime - event.downTime)) {
            KeyHold.Release.HOLD -> map.actionFor(code, hold = true)?.let(app::perform)
            KeyHold.Release.NONE -> Unit
            KeyHold.Release.SHORT -> when {
                short != null -> app.perform(short)
                code == KeyEvent.KEYCODE_BACK -> back()
            }
        }
        return true
    }

    // --- Settings → Remote buttons: the next press gets the action ---

    private val captureHold = KeyHold()

    /** A button just assigned to holding while still down: the rest of its press is swallowed. */
    private var assignedHold = -1

    /** The last button pressed for assigning, and when (see [onWindowFocus]). */
    private var captureCode = -1
    private var captureAt = 0L

    /** A button already reported as the TV's (by [onWindowFocus]): its cut-off key-up is no news. */
    private var reported = -1

    private fun capture(event: KeyEvent) {
        val code = event.keyCode
        // The press was cut off: the TV took the focus away while it was held.
        if (event.action == KeyEvent.ACTION_UP && event.isCanceled) {
            captureHold.clear()
            captureCode = -1
            assignedHold = -1
            if (code != reported) app.keys.takenBySystem(code)
            reported = -1
            return
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) reported = -1
        captureCode = code
        captureAt = SystemClock.uptimeMillis()
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (captureHold.down(code, event.repeatCount, event.eventTime)) {
                assignedHold = code
                app.keys.assign(code, hold = true)
            }
            return
        }
        if (code != captureHold.code || captureHold.held) return
        if (captureHold.up(code, event.eventTime - event.downTime)) {
            captureHold.clear()
            app.keys.assign(code, hold = true)
            return
        }
        captureHold.clear()
        if (code == KeyEvent.KEYCODE_BACK) {
            captureCode = -1
            app.keys.capturing = null
        } else {
            app.keys.assign(code, hold = false)
        }
    }

    /**
     * The window got or lost the focus. Lost right after a button was pressed for assigning: the
     * TV opened something of its own for it (Input, the assistant, …), so it's no button for us.
     */
    override fun onWindowFocus(hasFocus: Boolean) {
        if (hasFocus || captureCode == -1) return
        val code = captureCode
        captureCode = -1
        if (SystemClock.uptimeMillis() - captureAt > SYSTEM_WINDOW_MS) return
        captureHold.clear()
        reported = code
        // Its assignment is undone and it's awaited again: the rest of its press goes to that.
        assignedHold = -1
        app.keys.takenBySystem(code)
    }

    private companion object {
        /** The TV's own window comes up within this long after its button. */
        const val SYSTEM_WINDOW_MS = Timing.SYSTEM_WINDOW

        /**
         * Buttons that are no change of mind while OK is held: sound, and arrows (aiming the cursor,
         * like a controller's stick, which sends no keys).
         */
        val KEEP_LONG_PRESS = setOf(
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
        )
    }
}
