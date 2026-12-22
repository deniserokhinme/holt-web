package dev.erokhin.holt.web.input

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.erokhin.holt.web.state.Mode

/**
 * Holding OK on a page: after [delayMs] a ring of modes comes up around the cursor. An arrow
 * points at one ([focused]: ▲ scroll, ▼ select text, ◀ zoom, ▶ video; another arrow points
 * elsewhere), and letting go of OK picks it. Letting go without pointing at any is a right
 * click (a long press on the page); a short press is a click, as always.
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

    /** The ring is up. */
    var shown by mutableStateOf(false)
        private set

    /** The mode an arrow points at on the ring (null: none yet). */
    var focused by mutableStateOf<Mode?>(null)
        private set

    /** OK is held (and the ring is on). */
    var holding = false
        private set

    /** When OK went down. */
    private var downAt = 0L

    /** How OK was let go; [Picked]: with the ring pointing at [Picked.mode]. */
    sealed interface Release {
        data object Click : Release
        data object RightClick : Release
        data class Picked(val mode: Mode) : Release
    }

    fun down(now: Long) {
        holding = true
        downAt = now
        shown = false
        focused = null
    }

    /** Time to show the ring? True once, if OK is still held [delayMs] after it went down. */
    fun due(now: Long): Boolean {
        if (!holding || shown || now - downAt < delayMs) return false
        shown = true
        return true
    }

    /** An arrow while the ring is up points at a mode. Returns false if the ring isn't up. */
    fun point(dx: Int, dy: Int): Boolean {
        if (!shown) return false
        focused = when {
            dy < 0 -> Mode.SCROLL
            dy > 0 -> Mode.SELECT
            dx < 0 -> Mode.ZOOM
            else -> Mode.VIDEO
        }
        return true
    }

    /** OK let go: what it was. */
    fun up(now: Long): Release {
        val held = now - downAt
        val mode = focused
        cancel()
        return when {
            mode != null -> Release.Picked(mode)
            held < RIGHT_CLICK_MS -> Release.Click
            else -> Release.RightClick
        }
    }

    fun cancel() {
        holding = false
        shown = false
        focused = null
    }

    companion object {
        const val DEFAULT_MS = 1000L

        /** Held at least this long without picking: a right click, not a click (as a long press is). */
        const val RIGHT_CLICK_MS = 450L

        /** The choices in Settings → Cursor (0: no ring). */
        val CHOICES = listOf(500L, 1000L, 0L)
    }
}
