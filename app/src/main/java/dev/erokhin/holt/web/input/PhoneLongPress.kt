package dev.erokhin.holt.web.input

import dev.erokhin.holt.web.util.Timing
import kotlin.math.abs

/**
 * Phone remotes in swipe mode send a long press as two instant OK taps (down and up together)
 * about a second apart: one when the finger goes down, one when it's recognised. This tells that
 * pair apart from ordinary clicks.
 */
internal class PhoneLongPress {
    private var okDown = 0L
    private var lastInstant = 0L
    private var instantX = 0f
    private var instantY = 0f
    private var candidate = false

    /** OK went down at [time] with the cursor at ([x], [y]). */
    fun down(time: Long, x: Float, y: Float) {
        okDown = time
        candidate = lastInstant != 0L && time - lastInstant in GAP_MS &&
            abs(x - instantX) < 2f && abs(y - instantY) < 2f
    }

    /** OK went up at [time]. Returns true if this tap completes a phone long press. */
    fun up(time: Long, x: Float, y: Float): Boolean {
        val instant = time - okDown < INSTANT_MS
        if (instant && candidate) {
            candidate = false
            lastInstant = 0L
            return true
        }
        lastInstant = if (instant) time else 0L
        instantX = x
        instantY = y
        return false
    }

    companion object {
        /** An OK press shorter than this is "instant" (down and up sent together, as phone remotes do). */
        const val INSTANT_MS = Timing.INSTANT

        /** Gap between the two instant OK taps that make a long press. */
        val GAP_MS = Timing.PHONE_LONG_GAP
    }
}
