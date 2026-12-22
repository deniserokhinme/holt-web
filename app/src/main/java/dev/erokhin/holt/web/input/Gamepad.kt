package dev.erokhin.holt.web.input

import android.view.KeyEvent
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * A game controller (an Xbox one, say). Its buttons are buttons like a remote's: A is OK and B is
 * Back everywhere ([remoteKey]); the rest (Start, the bumpers and triggers, X, Y) can be assigned
 * in Settings → Remote buttons, like any remote button, and have defaults (see data/KeyMap).
 *
 * The sticks only matter on a page: the left one drives the cursor smoothly, the right one
 * scrolls. Elsewhere (menus, settings) Android itself turns the sticks and the D-pad into arrows.
 */
object Gamepad {
    /** The remote key a controller button stands for, or null if it's a button of its own. */
    fun remoteKey(code: Int): Int? = when (code) {
        KeyEvent.KEYCODE_BUTTON_A -> KeyEvent.KEYCODE_DPAD_CENTER
        KeyEvent.KEYCODE_BUTTON_B -> KeyEvent.KEYCODE_BACK
        else -> null
    }

    /**
     * A stick's position (-1…1) → the speed it asks for (-1…1): nothing in the dead zone around
     * the middle (sticks never rest exactly at 0), then slow near it, for aiming at small links.
     */
    fun curve(v: Float): Float {
        val a = abs(v)
        if (a < DEAD_ZONE) return 0f
        val t = min(1f, (a - DEAD_ZONE) / (1f - DEAD_ZONE))
        return sign(v) * t * t
    }

    const val DEAD_ZONE = 0.15f

    /** A trigger counts as pressed past this, and as let go below [TRIGGER_UP]. */
    const val TRIGGER_DOWN = 0.5f
    const val TRIGGER_UP = 0.3f
}

/** Where a controller's axes are, as one motion event reports them. */
data class Axes(
    val x: Float = 0f, val y: Float = 0f,
    val z: Float = 0f, val rz: Float = 0f,
    val hatX: Float = 0f, val hatY: Float = 0f,
    val lt: Float = 0f, val rt: Float = 0f,
) {
    /** Both sticks and the D-pad at rest (the triggers don't count: nothing else reads them). */
    val centered: Boolean
        get() = Gamepad.curve(x) == 0f && Gamepad.curve(y) == 0f && Gamepad.curve(z) == 0f &&
            Gamepad.curve(rz) == 0f && hatX.roundToInt() == 0 && hatY.roundToInt() == 0
}

/**
 * The parts of a controller that come as axes but are buttons: the D-pad (on most controllers a
 * "hat") and the triggers. Reports them as key presses, down and up, like a remote's.
 */
class AxisKeys {
    /** The D-pad direction pressed on each axis (-1, 0, 1), as reported so far. */
    private var hatX = 0
    private var hatY = 0
    private var lt = false
    private var rt = false

    /**
     * The keys that went down (true) or up (false) since the last [update]. [dpad]: report the
     * D-pad (on a page; elsewhere Android turns it into arrows itself). A key reported down is
     * always reported up, even once [dpad] is off, so nothing stays pressed. [triggers]: report
     * the triggers (not on controllers that send them as keys of their own as well).
     */
    fun update(a: Axes, dpad: Boolean, triggers: Boolean = true): List<Pair<Int, Boolean>> {
        val keys = ArrayList<Pair<Int, Boolean>>(2)
        hatX = hat(hatX, if (dpad) a.hatX.roundToInt() else 0, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, keys)
        hatY = hat(hatY, if (dpad) a.hatY.roundToInt() else 0, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, keys)
        lt = trigger(lt, if (triggers) a.lt else 0f, KeyEvent.KEYCODE_BUTTON_L2, keys)
        rt = trigger(rt, if (triggers) a.rt else 0f, KeyEvent.KEYCODE_BUTTON_R2, keys)
        return keys
    }

    private fun hat(was: Int, now: Int, minus: Int, plus: Int, keys: MutableList<Pair<Int, Boolean>>): Int {
        if (now == was) return was
        if (was != 0) keys += (if (was < 0) minus else plus) to false
        if (now != 0) keys += (if (now < 0) minus else plus) to true
        return now
    }

    private fun trigger(was: Boolean, value: Float, code: Int, keys: MutableList<Pair<Int, Boolean>>): Boolean {
        val now = if (was) value > Gamepad.TRIGGER_UP else value > Gamepad.TRIGGER_DOWN
        if (now != was) keys += code to now
        return now
    }
}
