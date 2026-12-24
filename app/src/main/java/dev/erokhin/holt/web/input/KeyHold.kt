package dev.erokhin.holt.web.input

import dev.erokhin.holt.web.util.Timing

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

    /** Buttons whose hold already happened during their current press (one may be overtaken). */
    private val done = HashSet<Int>()

    /** A key-down (or its repeat); returns true once, when the press becomes a hold. */
    fun down(code: Int, repeat: Int, time: Long): Boolean {
        if (repeat == 0) {
            this.code = code
            since = time
            held = false
            done.remove(code)
            return false
        }
        if (held || code != this.code || time - since < holdMs) return false
        held = true
        done.add(code)
        return true
    }

    /** What a button's release does ([release]). */
    enum class Release {
        /** Its hold happens now (held long, no repeats told before). */
        HOLD,

        /** A short press. */
        SHORT,

        /** Nothing: its hold already happened. */
        NONE,
    }

    /**
     * A button with a hold action went up after [heldMs]. If another button went down meanwhile
     * and took over, this one is judged by its own length (its hold, if it already happened,
     * isn't repeated); the other one's press stays.
     */
    fun release(code: Int, heldMs: Long): Release {
        val wasDone = done.remove(code)
        if (code != this.code) {
            return when {
                heldMs < holdMs -> Release.SHORT
                wasDone -> Release.NONE
                else -> Release.HOLD
            }
        }
        val late = up(code, heldMs)
        val wasHeld = held
        clear()
        return when {
            late -> Release.HOLD
            wasHeld -> Release.NONE
            else -> Release.SHORT
        }
    }

    /**
     * The button went up after [heldMs]. Returns true if that makes it a hold now: it was held
     * long enough but sent no repeats to tell (some remotes and buttons don't), so the hold
     * happens on the release. The press is still remembered: [clear] forgets it.
     */
    fun up(code: Int, heldMs: Long): Boolean {
        val late = code == this.code && !held && heldMs >= holdMs
        if (late) held = true
        return late
    }

    /** The button went up: forget the press. */
    fun clear() {
        code = -1
    }

    companion object {
        /** "Hold" in Settings → Remote buttons: half a second. */
        const val HOLD_MS = Timing.HOLD
    }
}
