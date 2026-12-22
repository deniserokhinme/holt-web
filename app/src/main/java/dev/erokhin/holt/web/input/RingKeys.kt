package dev.erokhin.holt.web.input

import android.os.SystemClock
import android.view.View
import dev.erokhin.holt.web.state.Mode

/**
 * The keys of the ring of modes ([ModeWheel]), for [CursorController]: OK held brings the ring
 * up, an arrow chooses, OK on it right-clicks, [close] (Back) closes it. While OK is held or the
 * ring is up, the cursor gets no arrows; key-ups still go on (an arrow pressed before OK must
 * still stop the cursor).
 *
 * With the ring on, the page is only pressed once OK is let go ([Host.click], [Host.rightClick]),
 * so the ring has the time to come up first.
 */
class RingKeys(private val view: View, val wheel: ModeWheel, private val host: Host) {
    interface Host {
        /** OK may bring the ring up now (not in scroll mode or while selecting text). */
        fun canStart(): Boolean

        /** OK went down ([down]) or up on the ring's account: the cursor shows it. */
        fun press(down: Boolean)

        /** A click on the page under the cursor. */
        fun click()

        /** A right click (a long press) on the page under the cursor. */
        fun rightClick()

        /** A mode was chosen on the ring and goes on. */
        fun pick(mode: Mode)

        /** Something happened: the cursor isn't idle. */
        fun touch()
    }

    private val show = Runnable { if (wheel.due(SystemClock.uptimeMillis())) host.touch() }

    private val pickChosen = Runnable {
        val mode = wheel.chosen ?: return@Runnable
        wheel.cancel()
        host.pick(mode)
    }

    /** The arrow that chose: held on, it's still that choice, not the mode's. */
    private var choosingArrow = false

    /** Returns true if [g] was the ring's. */
    fun onGesture(g: Gesture): Boolean {
        if (choosingArrow && g is Gesture.Arrow) {
            if (!g.down) choosingArrow = false
            return true
        }
        return when (g) {
            is Gesture.Ok -> onOk(g)
            is Gesture.Arrow -> {
                if (!g.down || !(wheel.holding || wheel.shown)) return false
                onArrow(g)
                true
            }
            is Gesture.Stick -> wheel.holding || wheel.shown
        }
    }

    /** An arrow went down with OK held or the ring up: on the open ring, it chooses. */
    private fun onArrow(g: Gesture.Arrow) {
        if (g.repeat > 0) return
        wheel.choose(g.dx, g.dy) ?: return
        // The chosen section grows on the ring (ModeRing) before its mode goes on.
        choosingArrow = true
        host.press(false)
        host.touch()
        view.postDelayed(pickChosen, CHOSEN_MS)
    }

    private fun onOk(g: Gesture.Ok): Boolean {
        if (!wheel.on && !wheel.shown) return false
        // A mode is about to go on: OK waits for it.
        if (wheel.chosen != null) return true
        host.touch()
        if (g.down) {
            if (!wheel.shown && !host.canStart()) return false
            if (g.repeat == 0) {
                host.press(true)
                val starting = !wheel.shown
                wheel.down(SystemClock.uptimeMillis())
                if (starting) {
                    view.removeCallbacks(show)
                    view.postDelayed(show, wheel.delayMs)
                }
            }
            return true
        }
        if (!wheel.holding) return false
        view.removeCallbacks(show)
        host.press(false)
        // A phone app's long press (see PhoneGestures) is a long press, whatever the ring.
        val release = if (g.longTap) ModeWheel.Release.RIGHT_CLICK.also { wheel.cancel() } else wheel.up(SystemClock.uptimeMillis())
        when (release) {
            ModeWheel.Release.CLICK -> host.click()
            ModeWheel.Release.RIGHT_CLICK -> host.rightClick()
            ModeWheel.Release.OPEN -> Unit
        }
        return true
    }

    /** Closes the ring if it's up (Back; leaving the page). Returns false if it wasn't. */
    fun close(): Boolean {
        if (!wheel.shown) return false
        view.removeCallbacks(show)
        view.removeCallbacks(pickChosen)
        wheel.cancel()
        host.press(false)
        host.touch()
        return true
    }

    private companion object {
        /** The chosen section grows on the ring this long before its mode goes on. */
        const val CHOSEN_MS = 300L
    }
}
