package dev.erokhin.holt.web.input

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.erokhin.holt.web.state.Mode

/**
 * Holding OK on a page: after [delayMs] a ring of modes comes up around the cursor, and stays up
 * once OK is let go. An arrow then turns a mode on ([choose]: ▲ scroll, ▼ select text, ◀ zoom,
 * ▶ video). OK on the ring is a right click (a long press on the page); Back closes it. A short
 * press is a click, as always.
 *
 * Most TV remotes send nothing for an arrow while OK is held, so the ring can't count on both at
 * once. One that can (a controller, the emulator) may point while still holding OK ([focused]):
 * letting go turns that mode on.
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

    /** OK is held: the press that may bring the ring up, or one on the ring that's up. */
    var holding = false
        private set

    /** The ring is up, OK isn't held and nothing is chosen yet: an arrow chooses, OK right-clicks. */
    val open: Boolean get() = shown && !holding && chosen == null

    /** Chosen with an arrow: the ring shows it a moment (see [choose]) before it goes. */
    var chosen: Mode? = null
        private set

    /** When OK went down. */
    private var downAt = 0L

    /** The press held now went down with the ring already up. */
    private var onRing = false

    /** How OK was let go. */
    sealed interface Release {
        data object Click : Release
        data object RightClick : Release
        /** The ring is up and stays up: now an arrow points, OK chooses. */
        data object Open : Release
        data class Picked(val mode: Mode) : Release
    }

    fun down(now: Long) {
        holding = true
        downAt = now
        onRing = shown
        if (!onRing) focused = null
    }

    /** Time to show the ring? True once, if OK is still held [delayMs] after it went down. */
    fun due(now: Long): Boolean {
        if (!holding || onRing || shown || now - downAt < delayMs) return false
        shown = true
        return true
    }

    /** An arrow with OK held and the ring up points at a mode. Returns false if the ring isn't up. */
    fun point(dx: Int, dy: Int): Boolean {
        if (!shown) return false
        focused = modeOf(dx, dy)
        return true
    }

    /**
     * An arrow on the [open] ring: its mode, which it shows as [focused] and [chosen] until
     * [cancel] takes the ring away. Null if the ring isn't open.
     */
    fun choose(dx: Int, dy: Int): Mode? {
        if (!open) return null
        val mode = modeOf(dx, dy)
        focused = mode
        chosen = mode
        return mode
    }

    private fun modeOf(dx: Int, dy: Int): Mode = when {
        dy < 0 -> Mode.SCROLL
        dy > 0 -> Mode.SELECT
        dx < 0 -> Mode.ZOOM
        else -> Mode.VIDEO
    }

    /** OK let go: what it was. */
    fun up(now: Long): Release {
        val held = now - downAt
        val mode = focused
        val wasShown = shown
        if (wasShown && !onRing && mode == null) {
            // The ring just came up: it stays for the arrows.
            holding = false
            return Release.Open
        }
        cancel()
        return when {
            mode != null -> Release.Picked(mode)
            wasShown -> Release.RightClick
            held < RIGHT_CLICK_MS -> Release.Click
            else -> Release.RightClick
        }
    }

    fun cancel() {
        holding = false
        shown = false
        focused = null
        chosen = null
        onRing = false
    }

    companion object {
        const val DEFAULT_MS = 1000L

        /** Held at least this long without picking: a right click, not a click (as a long press is). */
        const val RIGHT_CLICK_MS = 450L

        /** The choices in Settings → Cursor (0: no ring). */
        val CHOICES = listOf(500L, 1000L, 0L)
    }
}
