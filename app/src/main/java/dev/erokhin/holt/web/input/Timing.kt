package dev.erokhin.holt.web.input

import dev.erokhin.holt.web.engine.GeckoRuntimes

/**
 * Every timing of the remote's buttons in one place (milliseconds), so they can be seen and tuned
 * together. The classes that use them keep their own names for them (`KeyHold.HOLD_MS`, …).
 */
object Timing {
    /** OK held this long is a long press: the same as the page's own (Gecko's), so a press is long for both or for neither. */
    const val LONG_PRESS = GeckoRuntimes.LONG_PRESS_MS

    /** "Hold" for a button with an action for holding (Settings → Remote buttons), and for assigning one. */
    const val HOLD = 500L

    /** A press shorter than this is "instant": down and up sent together, as phone remote apps do. */
    const val INSTANT = 30L

    /** Gap between a phone app's two instant OK taps that make a long press. */
    val PHONE_LONG_GAP = 850L..1200L

    /** Taps on one axis closer than this are a streak (a phone's swipe); closer than the minimum count as the minimum. */
    const val TAP_STREAK = 650L
    const val TAP_STREAK_MIN_GAP = 150L

    /** An OK this soon after a long one ends is a TCL remote's echo of it, dropped. */
    const val OK_ECHO = 320L

    /** ▲ at the top edge let go sooner than this is a tap (to the top bar), not a hold. */
    const val TOP_TAP = 200L

    /** ▲ held this long in the top bar starts scrolling the page smoothly. */
    const val BAR_HOLD = 300L

    /** No arrow or OK for this long: the cursor hides. */
    const val IDLE = 4000L

    /** The TV's own window comes up within this long after one of its buttons (Input, the assistant). */
    const val SYSTEM_WINDOW = 800L
}
