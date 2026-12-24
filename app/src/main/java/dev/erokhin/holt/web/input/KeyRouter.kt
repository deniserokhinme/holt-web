package dev.erokhin.holt.web.input

import dev.erokhin.holt.web.util.Timing
import dev.erokhin.holt.web.state.Gesture
import dev.erokhin.holt.web.util.Press
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import dev.erokhin.holt.web.data.RemoteAction
import dev.erokhin.holt.web.state.CursorSource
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
class KeyRouter(private val host: Host, private val now: () -> Long = SystemClock::uptimeMillis) : InputManager.Router {
    /** What the router needs of the app (HoltApp is one; tests have their own). */
    interface Host {
        /** Settings → Remote buttons waits for a button to assign it. */
        val capturing: Boolean
        fun assign(code: Int, hold: Boolean)
        /** The button is the TV's own (it opened something of the TV's): it can't be assigned. */
        fun takenBySystem(code: Int)
        fun stopCapturing()

        /** What a button is assigned to (Settings → Remote buttons): pressed, or held ([hold]). */
        fun actionFor(code: Int, hold: Boolean): RemoteAction?
        fun hasHold(code: Int): Boolean
        fun perform(action: RemoteAction, repeat: Boolean = false)

        /** "What is this device?" is up. */
        val asking: Boolean
        /** A press of [from]'s, for state/Controllers to tell what it is. */
        fun observe(press: Press, from: Remote)

        /** Another button before the long-press menu opened: no menu. */
        fun cancelPendingMenu()
        /** Back; false: nothing left to close (the app goes to the background). */
        fun back(): Boolean
        fun exit()

        /** The address editor is open; a dialog is open; the page (or an add-on's popup) is on top (see Navigator). */
        val typing: Boolean
        val dialog: Boolean
        val pageHasKeys: Boolean

        /** The page's own takers, before the cursor: the mode that's on, "Continue from …?", a full-screen video. */
        fun pageKey(press: Press): Boolean

        val cursorX: Float
        val cursorY: Float
        fun onGesture(g: Gesture, from: CursorSource)
    }

    /**
     * Returns true if the key was used; false lets the UI (Compose focus) have it. Who took a
     * press is kept on its device ([Remote.owners]): the same button on two remotes is two presses.
     */
    override fun onKey(event: KeyEvent, from: Remote): Boolean = onKey(Press.of(event), from)

    fun onKey(event: Press, from: Remote): Boolean {
        val code = event.code
        val down = event.down
        val owners = from.owners
        if (down && event.repeat == 0) {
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
    private fun route(event: Press, from: Remote, owned: Boolean): Boolean {
        val code = event.code
        val down = event.down

        if (host.capturing) {
            capture(event)
            return true
        }
        // The rest of a press that was just assigned to holding (its repeats, its key-up) does
        // nothing: it was the assigning. Cut off by the TV, it was the TV's button after all.
        if (code == assignedHold) {
            if (!down) {
                assignedHold = -1
                if (event.canceled) capture(event)
            }
            return true
        }

        // "What is this device?": its buttons answer it. Checked before observing, so the key-up
        // that brings the question up still reaches the cursor (or it would keep moving).
        val asking = host.asking
        host.observe(event, from)
        if (asking && !owned) {
            if (code == KeyEvent.KEYCODE_BACK) {
                if (!down) back()
                return true
            }
            return false
        }

        // Another button before the long-press menu opened (Back while OK is held): no menu.
        if (down && event.repeat == 0 && !isOkKey(code) && code !in KEEP_LONG_PRESS) host.cancelPendingMenu()

        if (assigned(event, from, owned)) return true

        if (code == KeyEvent.KEYCODE_BACK) {
            if (!down) back()
            return true
        }

        if (owned || host.pageHasKeys) {
            // The mode that's on, "Continue from …?", a full-screen video take their keys first.
            if (host.pageKey(event)) return true
            // The cursor gets the press as its device reads it.
            val g = from.translate(event, host.cursorX, host.cursorY) ?: return false
            host.onGesture(g, from)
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
        val page = host.pageHasKeys && !host.capturing
        val triggerKeys = event.device?.hasKeys(KeyEvent.KEYCODE_BUTTON_L2)?.firstOrNull() == true
        for ((code, down) in from.axisKeys.update(a, dpad = page, triggers = !triggerKeys)) {
            val at = event.eventTime
            val downAt = if (down) at.also { axisDownAt[code] = it } else axisDownAt.remove(code) ?: at
            send(
                KeyEvent(
                    downAt, at, if (down) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, code, 0, 0, event.deviceId, 0, 0,
                    InputDevice.SOURCE_GAMEPAD,
                ),
            )
        }
        if (!page) {
            from.stop()
            return false
        }
        host.onGesture(Gesture.Stick(Gamepad.curve(a.x), Gamepad.curve(a.y), scroll = false), from)
        host.onGesture(Gesture.Stick(Gamepad.curve(a.z), Gamepad.curve(a.rz), scroll = true), from)
        // At rest it goes on to Android too: if it made arrows of the sticks before (in a menu),
        // this lets them go.
        return !a.centered
    }

    private fun back() {
        if (!host.back()) host.exit()
    }

    // --- Assigned buttons ---

    /**
     * Runs what a button is assigned to. Keys with a "hold" action wait to see how long they're
     * pressed. [owned]: the rest of a press we took (it finishes here, whatever opened meanwhile).
     */
    private fun assigned(event: Press, from: Remote, owned: Boolean): Boolean {
        val code = event.code
        val short = host.actionFor(code, hold = false)
        val hasHold = host.hasHold(code)
        if (short == null && !hasHold) return false
        // While typing, letters and digits stay letters and digits; a dialog keeps the remote
        // inside till answered (no menu opening under it). Back still goes through.
        if ((host.typing || host.dialog) && code != KeyEvent.KEYCODE_BACK && !owned) return false

        val down = event.down
        // Each device times its own held buttons.
        val hold = from.hold
        if (!hasHold) {
            // Page up / down repeat while held; everything else fires once.
            if (down && (event.repeat == 0 || short!!.repeats)) host.perform(short!!, repeat = event.repeat > 0)
            return true
        }
        if (down) {
            if (hold.down(code, event.repeat, event.time)) host.actionFor(code, hold = true)?.let { host.perform(it) }
            return true
        }
        // Two buttons held at once are each judged by their own press (see KeyHold.release).
        when (hold.release(code, event.heldMs)) {
            KeyHold.Release.HOLD -> host.actionFor(code, hold = true)?.let { host.perform(it) }
            KeyHold.Release.NONE -> Unit
            KeyHold.Release.SHORT -> when {
                short != null -> host.perform(short)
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

    private fun capture(event: Press) {
        val code = event.code
        // The press was cut off: the TV took the focus away while it was held.
        if (!event.down && event.canceled) {
            captureHold.clear()
            captureCode = -1
            assignedHold = -1
            if (code != reported) host.takenBySystem(code)
            reported = -1
            return
        }
        if (event.down && event.repeat == 0) reported = -1
        captureCode = code
        captureAt = now()
        if (event.down) {
            if (captureHold.down(code, event.repeat, event.time)) {
                assignedHold = code
                host.assign(code, hold = true)
            }
            return
        }
        if (code != captureHold.code || captureHold.held) return
        if (captureHold.up(code, event.heldMs)) {
            captureHold.clear()
            host.assign(code, hold = true)
            return
        }
        captureHold.clear()
        if (code == KeyEvent.KEYCODE_BACK) {
            captureCode = -1
            host.stopCapturing()
        } else {
            host.assign(code, hold = false)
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
        if (now() - captureAt > SYSTEM_WINDOW_MS) return
        captureHold.clear()
        reported = code
        // Its assignment is undone and it's awaited again: the rest of its press goes to that.
        assignedHold = -1
        host.takenBySystem(code)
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
