package dev.erokhin.holt.web.input

import android.view.KeyEvent
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.state.Overlay
import dev.erokhin.holt.web.util.isOkKey

/**
 * Routes remote buttons, in this order: assigning a button in settings, finishing a long press, buttons assigned to actions (short or held), Back, and the cursor.
 * Whatever is left goes to the focused UI.
 */
class RemoteKeys(private val app: HoltApp, private val onExit: () -> Unit) {
    private val cursor get() = app.cursor
    private val nav get() = app.nav

    /** Returns true if the key was used; false lets the UI (Compose focus) have it. */
    fun dispatch(event: KeyEvent): Boolean {
        val code = event.keyCode
        val down = event.action == KeyEvent.ACTION_DOWN

        if (app.keys.capturing != null) {
            capture(event)
            return true
        }

        // "What is this device?": its buttons answer it. Checked before observing, so the key-up
        // that brings the question up still reaches the cursor (or it would keep moving).
        val asking = app.controllers.asking != null
        app.controllers.observe(event)
        if (asking) {
            if (code == KeyEvent.KEYCODE_BACK) {
                if (!down) back()
                return true
            }
            return false
        }

        // The key-up of a held OK finishes the long press, even if a menu opened meanwhile.
        if (!down && cursor.pressing && isOkKey(code)) {
            cursor.onKey(event)
            // A phone's long press is still held for a moment: the cursor reports its end itself.
            if (!cursor.pressing) app.startPendingSelection()
            return true
        }

        if (assigned(event)) return true

        if (code == KeyEvent.KEYCODE_BACK) {
            if (!down) back()
            return true
        }

        if (cursorHasKeys()) {
            // Zoom mode: ◀ ▶ zoom, ▼ resets, OK leaves.
            if (!cursor.selecting && app.page.onZoomKey(event)) return true
            // "Continue from …?" takes OK while it's up.
            if (nav.overlay == Overlay.NONE && !cursor.selecting && app.watching.onKey(event)) return true
            // A full-screen video takes OK and ◀ ▶ (▲ ▼ give them back to the cursor).
            if (app.video.onKey(event)) return true
            return cursor.onKey(event)
        }
        return false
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

    private var heldCode = -1
    private var heldSince = 0L
    private var holdFired = false

    /** Runs what a button is assigned to. Keys with a "hold" action wait to see how long they're pressed. */
    private fun assigned(event: KeyEvent): Boolean {
        val code = event.keyCode
        val map = app.keys.map
        val short = map.actionFor(code, hold = false)
        val hasHold = map.hasHold(code)
        if (short == null && !hasHold) return false
        // While typing, letters and digits stay letters and digits.
        if (nav.overlay == Overlay.ADDRESS && code != KeyEvent.KEYCODE_BACK) return false

        val down = event.action == KeyEvent.ACTION_DOWN
        if (!hasHold) {
            // Page up / down repeat while held; everything else fires once.
            if (down && (event.repeatCount == 0 || short!!.repeats)) app.perform(short!!, repeat = event.repeatCount > 0)
            return true
        }
        if (down) {
            if (event.repeatCount == 0) {
                heldCode = code
                heldSince = event.eventTime
                holdFired = false
            } else if (!holdFired && heldCode == code && event.eventTime - heldSince >= HOLD_MS) {
                holdFired = true
                map.actionFor(code, hold = true)?.let(app::perform)
            }
            return true
        }
        val fired = holdFired && heldCode == code
        heldCode = -1
        if (fired) return true
        when {
            short != null -> app.perform(short)
            code == KeyEvent.KEYCODE_BACK -> back()
        }
        return true
    }

    // --- Settings → Remote buttons: the next press gets the action ---

    private var captureCode = -1
    private var captureSince = 0L
    private var captureDone = false

    private fun capture(event: KeyEvent) {
        val code = event.keyCode
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.repeatCount == 0) {
                captureCode = code
                captureSince = event.eventTime
                captureDone = false
            } else if (!captureDone && code == captureCode && event.eventTime - captureSince >= HOLD_MS) {
                captureDone = true
                app.keys.assign(code, hold = true)
            }
            return
        }
        if (code != captureCode || captureDone) return
        captureCode = -1
        if (code == KeyEvent.KEYCODE_BACK) app.keys.capturing = null else app.keys.assign(code, hold = false)
    }

    private companion object {
        const val HOLD_MS = 500L
    }
}
