package dev.erokhin.holt.web.input

/**
 * Tells a short press from holding a button ([holdMs]), for one button at a time, from its
 * key-down repeats: buttons given an action for holding, and assigning one in settings.
 */
class KeyHold(private val holdMs: Long = HOLD_MS) {
    /** The button being pressed (-1: none). */
    var code = -1
        private set

    /** It has been held long enough: the hold already happened. */
    var held = false
        private set

    private var since = 0L

    /** A key-down (or its repeat); returns true once, when the press becomes a hold. */
    fun down(code: Int, repeat: Int, time: Long): Boolean {
        if (repeat == 0) {
            this.code = code
            since = time
            held = false
            return false
        }
        if (held || code != this.code || time - since < holdMs) return false
        held = true
        return true
    }

    /** The button went up: forget the press. */
    fun clear() {
        code = -1
    }

    companion object {
        /** "Hold" in Settings → Remote buttons: half a second. */
        const val HOLD_MS = 500L
    }
}
