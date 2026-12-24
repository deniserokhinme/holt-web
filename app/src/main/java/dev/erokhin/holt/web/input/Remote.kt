package dev.erokhin.holt.web.input

import android.view.KeyEvent
import dev.erokhin.holt.web.state.CursorSource
import dev.erokhin.holt.web.state.Drift
import dev.erokhin.holt.web.state.Gesture
import dev.erokhin.holt.web.util.OK_KEYS
import dev.erokhin.holt.web.util.Press
import dev.erokhin.holt.web.util.isOkKey

/**
 * One input device: a remote, a phone remote app, a keyboard, a game controller. [InputManager]
 * keeps one per device, made the first time it sends something, and every event of the device
 * goes to it first. What it does with its presses is its own: a phone app's long press is two
 * taps, its quick taps in a row a speed; a controller's A is OK and its sticks move the cursor. So
 * two people pressing at once never mix up each other's presses (they still share one cursor).
 *
 * [hold] times its buttons with an action for holding; it goes on to a new object if what the
 * device is changes (see [InputManager]).
 */
abstract class Remote internal constructor(val key: String, val hold: KeyHold) : CursorSource {
    enum class Kind { TV, PHONE, GAMEPAD }

    abstract val kind: Kind

    /** Presses under way, by key code: true if the app took the key-down, false if the UI did (see KeyRouter). */
    internal val owners = HashMap<Int, Boolean>()

    /** What the device says about itself, for state/Controllers to tell what it is (set by [InputManager]). */
    var name: String = key
        internal set

    /** The Google TV remote service: a phone app for sure. */
    var phoneService = false
        internal set

    /** Keys sent by software, with no device of their own: could be anything. */
    var software = true
        internal set

    /** The key as the app reads it: null drops it (nobody pressed it); it may be another key (a controller's A is OK). */
    open fun read(event: KeyEvent): KeyEvent? = event

    /** The press as a gesture for the cursor; null: not a cursor key. ([x], [y]): where the cursor is. */
    open fun translate(press: Press, x: Float, y: Float): Gesture? = plain(press)

    override val phone: Boolean get() = kind == Kind.PHONE
}

/**
 * A real remote, or a keyboard: buttons that are held. Holding is how it speeds up and how it
 * long-presses; quick presses in a row are someone aiming, so they stay small steps. A device not
 * known yet is one of these until state/Controllers learns or is told what it is.
 */
open class TvRemote internal constructor(key: String, hold: KeyHold = KeyHold()) : Remote(key, hold) {
    override val kind get() = Kind.TV

    /** Some remotes (TCL's) send an OK of their own right after a long one. */
    private val echo = OkEcho()

    override fun read(event: KeyEvent): KeyEvent? {
        if (isOkKey(event.keyCode) &&
            echo.drop(event.action == KeyEvent.ACTION_DOWN, event.repeatCount, event.downTime, event.eventTime)
        ) return null
        return event
    }
}

/**
 * A phone remote app. It can't hold a button: its D-pad and swipes send only instant taps, so its
 * quick taps in a row are a speed ([TapStreak], one per axis: a diagonal swipe comes as ▶▼▶▼…),
 * and its long press comes as two instant OK taps a second apart ([PhoneLongPress]).
 */
class PhoneRemote internal constructor(key: String, hold: KeyHold = KeyHold()) : Remote(key, hold) {
    override val kind get() = Kind.PHONE

    private val longPress = PhoneLongPress()
    internal val axisX = TapStreak()
    internal val axisY = TapStreak()

    private fun axis(dx: Int) = if (dx != 0) axisX else axisY

    override fun translate(press: Press, x: Float, y: Float): Gesture? {
        val g = plain(press) ?: return null
        if (g !is Gesture.Ok) return g
        if (press.down) {
            if (press.repeat == 0) longPress.down(press.time, x, y)
            return g
        }
        return if (longPress.up(press.time, x, y)) g.copy(longTap = true) else g
    }

    override fun tap(dx: Int, dy: Int, now: Long, factor: Float) = axis(dx).tap(dx + dy, now, factor, phone = true)

    override fun stepScale(dx: Int, dy: Int) = axis(dx).singleScale

    override fun release(dx: Int, dy: Int, heldMs: Long) = axis(dx).release(heldMs)

    override fun streaking(dx: Int, dy: Int, now: Long) = axis(dx).streaking(dx + dy, now)

    override val gliding: Boolean get() = axisX.speed != 0f || axisY.speed != 0f

    override fun advance(now: Long, dt: Float, factor: Float, into: Drift) {
        into.x += axisX.advance(now, dt)
        into.y += axisY.advance(now, dt)
    }

    override fun stopStreaks() {
        axisX.stop()
        axisY.stop()
    }

    override fun stopSideways() = axisX.stop()
}

/**
 * A game controller. Its buttons are a remote's (A is OK, B is Back, see [Gamepad.remoteKey]);
 * on a page its left stick moves the cursor and the right one scrolls, at a speed, until let go.
 * Its D-pad and triggers come as axes and are made into keys here ([axisKeys]), each
 * controller its own.
 */
class GamepadRemote internal constructor(key: String, hold: KeyHold = KeyHold()) : TvRemote(key, hold) {
    override val kind get() = Kind.GAMEPAD

    internal val axisKeys = AxisKeys()

    /** When each key [axisKeys] reported down went down, for its key-up. */
    internal val axisDownAt = HashMap<Int, Long>()

    /** The sticks' speeds (-1…1, see [Gamepad.curve]). */
    private var stickX = 0f
    private var stickY = 0f
    private var scrollX = 0f
    private var scrollY = 0f

    override fun read(event: KeyEvent): KeyEvent? {
        val e = super.read(event) ?: return null
        val code = Gamepad.remoteKey(e.keyCode) ?: return e
        return KeyEvent(e.downTime, e.eventTime, e.action, code, e.repeatCount, e.metaState, e.deviceId, e.scanCode, e.flags, e.source)
    }

    override fun stick(g: Gesture.Stick) {
        if (g.scroll) {
            scrollX = g.x
            scrollY = g.y
        } else {
            stickX = g.x
            stickY = g.y
        }
    }

    override val moving: Boolean get() = stickX != 0f || stickY != 0f || scrollX != 0f || scrollY != 0f

    override fun advance(now: Long, dt: Float, factor: Float, into: Drift) {
        val s = STICK_SPEED * factor * dt
        into.x += stickX * s
        into.y += stickY * s
        into.scrollX += scrollX * s
        into.scrollY += scrollY * s
    }

    override fun stop() {
        stickX = 0f
        stickY = 0f
        scrollX = 0f
        scrollY = 0f
    }

    companion object {
        /** A stick pushed all the way: px per second, as fast as a held arrow gets. */
        const val STICK_SPEED = 2400f
    }
}

/** Arrows and OK as they are. */
internal fun plain(p: Press): Gesture? = when (p.code) {
    KeyEvent.KEYCODE_DPAD_LEFT -> Gesture.Arrow(-1, 0, p.down, p.repeat, p.heldMs)
    KeyEvent.KEYCODE_DPAD_RIGHT -> Gesture.Arrow(1, 0, p.down, p.repeat, p.heldMs)
    KeyEvent.KEYCODE_DPAD_UP -> Gesture.Arrow(0, -1, p.down, p.repeat, p.heldMs)
    KeyEvent.KEYCODE_DPAD_DOWN -> Gesture.Arrow(0, 1, p.down, p.repeat, p.heldMs)
    in OK_KEYS -> Gesture.Ok(p.down, p.repeat)
    else -> null
}
