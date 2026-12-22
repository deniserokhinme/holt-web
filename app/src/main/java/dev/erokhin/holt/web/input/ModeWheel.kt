package dev.erokhin.holt.web.input

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.erokhin.holt.web.state.Mode

/**
 * The ring of modes, as a state machine (its keys: [RingKeys]; drawn by ui/browser/ModeRing).
 *
 * Holding OK on a page for [delayMs] brings the ring up; it stays once OK is let go (most TV
 * remotes send nothing for an arrow while OK is held). Then one arrow [choose]s a mode (▲ scroll,
 * ▼ select text, ◀ zoom, ▶ video), which the ring shows a moment before it goes on. OK on the
 * ring is a right click (a long press on the page). Let go sooner, OK is a click, or a right
 * click if held for [RIGHT_CLICK_MS].
 *
 * [delayMs] 0 (Settings → Cursor): no ring; holding OK is a long press while it's held, as before.
 */
class ModeWheel(delayMs: Long = DEFAULT_MS) {
    var delayMs = delayMs
        set(value) {
            field = value
            if (value <= 0L) cancel()
        }

    val on: Boolean get() = delayMs > 0L

    private sealed interface State {
        data object Idle : State
        /** OK went down at [downAt]; no ring yet. */
        data class Held(val downAt: Long) : State
        /** The ring came up, OK not let go yet. */
        data object Up : State
        /** The ring is up, waiting for an arrow or OK. */
        data object Open : State
        /** OK went down on the open ring. */
        data object OkOnRing : State
        /** An arrow chose [mode]; the ring shows it, then goes. */
        data class Chosen(val mode: Mode) : State
    }

    private var state by mutableStateOf<State>(State.Idle)

    /** The ring is on screen. */
    val shown: Boolean get() = state.let { it == State.Up || it == State.Open || it == State.OkOnRing || it is State.Chosen }

    /** OK is held, and the ring's. */
    val holding: Boolean get() = state.let { it is State.Held || it == State.Up || it == State.OkOnRing }

    /** The ring waits for an arrow or OK (OK: right click). */
    val open: Boolean get() = state == State.Open || state == State.OkOnRing

    /** The mode an arrow chose, about to go on. */
    val chosen: Mode? get() = (state as? State.Chosen)?.mode

    /** How OK was let go; [Release.OPEN]: the ring is up and stays. */
    enum class Release { CLICK, RIGHT_CLICK, OPEN }

    fun down(now: Long) {
        state = if (state == State.Open) State.OkOnRing else State.Held(now)
    }

    /** Time to show the ring? True once, if OK is still held [delayMs] after it went down. */
    fun due(now: Long): Boolean {
        val held = state as? State.Held ?: return false
        if (now - held.downAt < delayMs) return false
        state = State.Up
        return true
    }

    /** An arrow on the [open] ring: its mode, now [chosen]. Null if the ring isn't open. */
    fun choose(dx: Int, dy: Int): Mode? {
        if (state != State.Open) return null
        val mode = when {
            dy < 0 -> Mode.SCROLL
            dy > 0 -> Mode.SELECT
            dx < 0 -> Mode.ZOOM
            else -> Mode.VIDEO
        }
        state = State.Chosen(mode)
        return mode
    }

    /** OK let go: what it was. */
    fun up(now: Long): Release = when (val s = state) {
        is State.Held -> {
            state = State.Idle
            if (now - s.downAt < RIGHT_CLICK_MS) Release.CLICK else Release.RIGHT_CLICK
        }
        State.Up -> {
            state = State.Open
            Release.OPEN
        }
        // OK on the ring.
        else -> {
            state = State.Idle
            Release.RIGHT_CLICK
        }
    }

    fun cancel() {
        state = State.Idle
    }

    companion object {
        const val DEFAULT_MS = 1000L

        /** Held at least this long without the ring: a right click, not a click (as a long press is). */
        const val RIGHT_CLICK_MS = 450L

        /** The choices in Settings → Cursor (0: no ring). */
        val CHOICES = listOf(500L, 1000L, 0L)
    }
}
