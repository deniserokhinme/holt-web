package dev.erokhin.holt.web.input

import dev.erokhin.holt.web.util.Timing

/**
 * Some remotes (TCL's) send a short OK of their own 190–250 ms after OK was held and let go.
 * It would click on whatever the long press just brought up (the long-press menu),
 * so it's dropped, down and up, before anything sees it. A person hardly presses OK again that soon.
 *
 * Times are the key events' own (uptime, ms).
 */
class OkEcho {
    /** When the last long OK ended (0: the last OK was short, or the next one came). */
    private var longUpAt = 0L

    /** The echo's down was dropped: its repeats and up go too. */
    private var dropping = false

    /** True: this OK event (an OK key's down, repeat or up) is the echo, drop it. */
    fun drop(down: Boolean, repeat: Int, downTime: Long, eventTime: Long): Boolean {
        if (down) {
            if (repeat > 0) return dropping
            dropping = longUpAt != 0L && eventTime - longUpAt < ECHO_MS
            longUpAt = 0L
            return dropping
        }
        if (dropping) {
            dropping = false
            return true
        }
        longUpAt = if (eventTime - downTime >= LONG_MS) eventTime else 0L
        return false
    }

    companion object {
        /** An OK held this long is a long one (a long press, see CursorController). */
        const val LONG_MS = Timing.LONG_PRESS

        /** An OK this soon after a long one ends is its echo. */
        const val ECHO_MS = Timing.OK_ECHO
    }
}
