package dev.erokhin.holt.web.input

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min

/**
 * Tap streaks on one axis of the cursor (a diagonal swipe on a phone remote comes as ▶▼▶▼…, so
 * each axis has its own). Phone remote apps send only taps, never a hold: a streak turns the taps
 * into a speed, and the cursor moves at it until the next tap is due.
 *
 * Only a phone makes a streak: on a real remote quick presses are someone aiming at a small link,
 * and holding is how it speeds up. Which one it is comes from the device (state/Controllers);
 * for a device not known yet, an instant tap (down and up sent together) counts as a phone's.
 */
internal class TapStreak {
    var sign = 0
        private set
    var lastTap = 0L
        private set
    var streak = 0
        private set

    /** px/s, with its sign. */
    var speed = 0f
        private set

    /** Until when [speed] holds; then it eases off. */
    var until = 0L
        private set

    /** Average gap between the streak's taps (ms). */
    var interval = 0f
        private set

    /** The last press was instant (a phone remote's tap); a real button press is longer. */
    private var lastInstant = true

    /** The last tap's device: true a phone, false a remote, null not known (see [lastInstant]). */
    private var phone: Boolean? = null

    fun streaking(s: Int, now: Long) = s == sign && now - lastTap < STREAK_MS && (phone ?: lastInstant)

    /** The press went up after [heldMs]. */
    fun release(heldMs: Long) {
        lastInstant = heldMs < INSTANT_MS
    }

    /** A tap towards [s] from a phone ([phone] true), a remote (false) or either (null); returns true if it continues a streak. */
    fun tap(s: Int, now: Long, factor: Float, phone: Boolean? = null): Boolean {
        this.phone = phone
        val going = streaking(s, now)
        // Phone remotes don't tap evenly (250–350 ms, now and then 40–120 ms): the speed
        // follows an average, not the last gap, or it jerks.
        val gap = (now - lastTap).coerceIn(MIN_INTERVAL_MS, STREAK_MS).toFloat()
        sign = s
        lastTap = now
        if (!going) {
            streak = 0
            speed = 0f
            return false
        }
        interval = if (streak == 0) gap else interval * 0.6f + gap * 0.4f
        streak++
        val step = STREAK_STEPS[min(streak, STREAK_STEPS.size - 1)] * factor
        speed = s * step * 1000f / interval
        until = now + (interval * 1.3f).toLong()
        return true
    }

    /** Distance for this frame. */
    fun advance(now: Long, dt: Float): Float {
        if (speed == 0f) return 0f
        if (now > until) {
            speed *= exp(-dt / EASE_S)
            if (abs(speed) < 30f) speed = 0f
        }
        return speed * dt
    }

    fun stop() {
        speed = 0f
        streak = 0
    }

    companion object {
        /**
         * Presses on one axis closer than this are a streak. Phone remotes send ~4 a second,
         * and a diagonal swipe alternates the axes, so each axis sees about half of them.
         */
        const val STREAK_MS = 650L
        const val MIN_INTERVAL_MS = 150L

        /** A press shorter than this is a phone remote's tap (same as [PhoneLongPress.INSTANT_MS]). */
        const val INSTANT_MS = PhoneLongPress.INSTANT_MS

        /** Distance (px) per press for the 1st, 2nd, … press of a streak; the last one repeats. */
        val STREAK_STEPS = floatArrayOf(8f, 20f, 44f, 80f, 120f, 170f, 220f, 260f)

        /** How fast the speed fades once the taps stop (time constant, s). */
        const val EASE_S = 0.06f
    }
}
