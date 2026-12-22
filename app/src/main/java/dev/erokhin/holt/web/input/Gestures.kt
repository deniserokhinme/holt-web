package dev.erokhin.holt.web.input

import android.view.KeyEvent
import dev.erokhin.holt.web.data.ControllerKind
import dev.erokhin.holt.web.util.OK_KEYS

/** What a press means for the cursor, whatever device it came from (see [GestureSource]). */
sealed interface Gesture {
    /**
     * An arrow went down ([down]) or up; ([dx], [dy]) is its direction. [heldMs]: on the key-up,
     * how long it was pressed. [phone]: from a phone app (true), a remote (false), or not known (null).
     */
    data class Arrow(val dx: Int, val dy: Int, val down: Boolean, val repeat: Int, val heldMs: Long, val phone: Boolean?) : Gesture

    /** OK went down or up. [longTap]: on the key-up, this tap completes a phone app's long press. */
    data class Ok(val down: Boolean, val repeat: Int, val longTap: Boolean = false) : Gesture

    /**
     * A controller's stick moved: ([x], [y]) is the speed it asks for, -1…1 each (0, 0: let go,
     * see [Gamepad.curve]). [scroll]: the right stick, which scrolls the page instead of moving the cursor.
     */
    data class Stick(val x: Float, val y: Float, val scroll: Boolean) : Gesture
}

/** One key press, as the sources read it (a plain value, so they can be tested without Android). */
data class Press(val code: Int, val down: Boolean, val repeat: Int, val time: Long, val heldMs: Long) {
    companion object {
        fun of(event: KeyEvent) = Press(
            event.keyCode, event.action == KeyEvent.ACTION_DOWN, event.repeatCount, event.eventTime, event.eventTime - event.downTime,
        )
    }
}

/** Turns one kind of device's presses into [Gesture]s. */
interface GestureSource {
    /** Null: not a cursor key. ([x], [y]): where the cursor is. */
    fun translate(press: Press, x: Float, y: Float): Gesture?
}

/** A real remote: a press is what it is, and holding is how the cursor speeds up. */
object RemoteGestures : GestureSource {
    override fun translate(press: Press, x: Float, y: Float): Gesture? = plain(press, phone = false)
}

/**
 * A phone remote app, or a device not known yet (which may be one): it sends only instant taps,
 * and a long press as two of them a second apart ([PhoneLongPress]).
 */
class PhoneGestures : GestureSource {
    /** True: a phone for sure; null: not known yet. */
    var phone: Boolean? = true

    private val longPress = PhoneLongPress()

    override fun translate(press: Press, x: Float, y: Float): Gesture? {
        val g = plain(press, phone) ?: return null
        if (g !is Gesture.Ok) return g
        if (press.down) {
            if (press.repeat == 0) longPress.down(press.time, x, y)
            return g
        }
        return if (longPress.up(press.time, x, y)) g.copy(longTap = true) else g
    }
}

/** Arrows and OK as they are. */
internal fun plain(p: Press, phone: Boolean?): Gesture? = when (p.code) {
    KeyEvent.KEYCODE_DPAD_LEFT -> Gesture.Arrow(-1, 0, p.down, p.repeat, p.heldMs, phone)
    KeyEvent.KEYCODE_DPAD_RIGHT -> Gesture.Arrow(1, 0, p.down, p.repeat, p.heldMs, phone)
    KeyEvent.KEYCODE_DPAD_UP -> Gesture.Arrow(0, -1, p.down, p.repeat, p.heldMs, phone)
    KeyEvent.KEYCODE_DPAD_DOWN -> Gesture.Arrow(0, 1, p.down, p.repeat, p.heldMs, phone)
    in OK_KEYS -> Gesture.Ok(p.down, p.repeat)
    else -> null
}

/**
 * Gives each device its [GestureSource], from what it is ([kindOf]: detected, answered or guessed,
 * see state/Controllers). A gamepad's sticks will be a source of their own.
 */
class Gestures(private val kindOf: (deviceKey: String) -> ControllerKind?) {
    /** Per device: a phone's long press is two taps, both from the same device. */
    private val phones = HashMap<String, PhoneGestures>()

    fun translate(deviceKey: String, press: Press, x: Float, y: Float): Gesture? {
        val kind = kindOf(deviceKey)
        if (kind == ControllerKind.REMOTE) return RemoteGestures.translate(press, x, y)
        val source = phones.getOrPut(deviceKey) { PhoneGestures() }
        source.phone = if (kind == ControllerKind.PHONE) true else null
        return source.translate(press, x, y)
    }
}
