package dev.erokhin.holt.web.input

import android.os.SystemClock
import android.view.Choreographer
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import dev.erokhin.holt.web.engine.BrowserEngine
import dev.erokhin.holt.web.engine.hoverEvent
import dev.erokhin.holt.web.engine.scrollBy
import dev.erokhin.holt.web.engine.wheel
import dev.erokhin.holt.web.engine.wheelEvent
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign

/**
 * The cursor on web pages, driven by the remote's arrows and OK.
 *
 * - A short press moves 8 px (to hit small links); holding accelerates across the screen in about a second.
 * - Quick presses in a row (phone remote apps: their D-pad and swipes send only taps, never a hold)
 *   take bigger and bigger steps, and the cursor glides between them.
 * - At the top and bottom edge the page scrolls; ▲ at the top of a page goes to the top bar.
 * - OK is a finger tap; holding OK is a long press (Gecko's context menu, text selection).
 * - Scroll mode (assignable button): arrows scroll the page, the cursor is hidden.
 *
 * Coordinates are root-screen pixels; the page (GeckoView) occupies [pageRect].
 */
class CursorController(
    private val engine: BrowserEngine,
    private val callbacks: Callbacks,
) {
    interface Callbacks {
        /** OK has been held on the page long enough to count as a long press. */
        fun onLongPress() {}

        /**
         * A phone's long press (see [onKey]) was let go a moment after its key-up. Returns true if
         * that started selecting text.
         */
        fun onLongPressReleased(): Boolean = false

        /** The cursor is at the right edge and ▶ was pressed again. Returns true if that did something. */
        fun onRightEdgePush(): Boolean = false

        /** The cursor is at the left edge and ◀ was pressed again. Returns true if that did something. */
        fun onLeftEdgePush(): Boolean = false

        /** ▲ at the top of the page: go to the top bar. False if there's none (full screen). */
        fun onTopEdgePush(): Boolean = false

        /** Text selection: the cursor moved to (x, y) on screen. */
        fun onSelectionMove(x: Float, y: Float) {}

        /** Text selection with the cursor finished (OK pressed). */
        fun onSelectionDone() {}

        /** Text selection cancelled (Back). */
        fun onSelectionCancel() {}
    }

    var x by mutableFloatStateOf(0f)
        private set
    var y by mutableFloatStateOf(0f)
        private set
    var pressed by mutableStateOf(false)
        private set
    var scrollMode by mutableStateOf(false)
        private set

    /** Selecting text: the mouse button is held down and the cursor drags the selection. */
    var selecting by mutableStateOf(false)
        private set
    private var lastTopPress = 0L

    // Phone remote long press (swipe mode): two instant OK taps about a second apart.
    private var okDown = 0L
    private var lastInstantOk = 0L
    private var instantX = 0f
    private var instantY = 0f
    private var phoneLongPress = false

    /** When ▲ went down at the top edge (0 = not), to tell a tap from a hold. */
    private var topTap = 0L

    /** Last activity, for hiding the cursor when idle. */
    var lastActivity by mutableLongStateOf(SystemClock.uptimeMillis())
        private set

    /** Speed multiplier from settings (0.3 … 3.0). */
    var speedFactor = 1f

    private var screen = Rect.Zero
    var pageRect = Rect.Zero
        private set

    private var dirX = 0
    private var dirY = 0
    private var holdStart = 0L

    /**
     * Tap streaks, one per axis (a diagonal swipe on a phone remote comes as ▶▼▶▼…).
     * A streak turns the taps into a speed; the cursor moves at it until the next tap is due.
     */
    private class Axis {
        var sign = 0
        var lastTap = 0L
        var streak = 0
        /** px/s, with its sign. */
        var speed = 0f
        /** Until when [speed] holds; then it eases off. */
        var until = 0L
        /** Average gap between the streak's taps (ms). */
        var interval = 0f

        fun streaking(s: Int, now: Long) = s == sign && now - lastTap < STREAK_MS

        /** A tap towards [s]; returns true if it continues a streak. */
        fun tap(s: Int, now: Long, factor: Float): Boolean {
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
    }

    private val axisX = Axis()
    private val axisY = Axis()
    private var lastFrameNanos = 0L
    private var running = false
    private var initialized = false

    fun setBounds(screen: Rect, page: Rect) {
        this.screen = screen
        this.pageRect = page
        if (!initialized && screen.width > 0f) {
            x = screen.center.x
            y = page.center.y
            initialized = true
        }
        clamp()
    }

    /** Handles the key if it's a cursor key. Returns true if it was used. */
    fun onKey(event: KeyEvent): Boolean {
        val down = event.action == KeyEvent.ACTION_DOWN
        if (barHold) {
            // ▲ held from the page into the top bar: its repeats may still come here until the
            // bar takes the focus; they keep scrolling the page.
            if (event.keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                if (!down) barHold = false
                return true
            }
            barHold = false
        }
        when (event.keyCode) {
            // ◀ / ▶ again at the screen's edge: Settings → Remote buttons → Screen edges.
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (edgePush(down, event.repeatCount, x <= screen.left + 1f, -1) && callbacks.onLeftEdgePush()) return true
                direction(down, event.repeatCount, -1, 0)
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (edgePush(down, event.repeatCount, x >= screen.right - 2f, 1) && callbacks.onRightEdgePush()) return true
                direction(down, event.repeatCount, 1, 0)
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                if (down && event.repeatCount == 0 && !scrollMode && !selecting && y <= pageRect.top + 2f) {
                    val now = SystemClock.uptimeMillis()
                    val atTop = engine.current.scrollY <= 0
                    // At the top of the page (or ▲ twice quickly) the top bar takes over.
                    if (atTop || now - lastTopPress < 600) {
                        lastTopPress = 0L
                        topTap = 0L
                        callbacks.onTopEdgePush()
                        return true
                    }
                    lastTopPress = now
                    topTap = now
                }
                // A short tap at the top edge (phone remotes send nothing else) goes to the top bar
                // on release; holding ▲ there scrolls the page up instead.
                if (!down && topTap != 0L) {
                    val quick = SystemClock.uptimeMillis() - topTap < TOP_TAP_MS
                    topTap = 0L
                    if (quick && !scrollMode && !selecting && y <= pageRect.top + 2f) {
                        direction(false, 0, 0, -1)
                        lastTopPress = 0L
                        callbacks.onTopEdgePush()
                        return true
                    }
                }
                direction(down, event.repeatCount, 0, -1)
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> direction(down, event.repeatCount, 0, 1)

            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                touch()
                if (scrollMode) {
                    // In scroll mode OK brings the cursor back.
                    if (!down) scrollMode = false
                    return true
                }
                if (selecting) {
                    if (down && event.repeatCount == 0) finishSelection()
                    return true
                }
                // OK goes down → finger down on the page; up → finger up. Holding OK is a
                // long press, which Gecko turns into a context menu (like a right click).
                if (down) {
                    if (event.repeatCount == 0) {
                        pressed = true
                        if (touch != null) pressEnd() // a phone long press still being held
                        okDown = event.eventTime
                        phoneLongPress = lastInstantOk != 0L &&
                            event.eventTime - lastInstantOk in PHONE_LONG_PRESS_MS &&
                            abs(x - instantX) < 2f && abs(y - instantY) < 2f
                        pressStart()
                    }
                } else {
                    pressed = false
                    // Phone remotes in swipe mode send a long press as two instant OK taps
                    // a second apart (one when the finger goes down, one when it's recognised):
                    // on the second one, the finger stays down long enough to be a long press.
                    val instant = event.eventTime - okDown < INSTANT_MS
                    if (instant && phoneLongPress) {
                        phoneLongPress = false
                        lastInstantOk = 0L
                        val t = touch
                        engine.view.postDelayed({
                            if (touch !== t) return@postDelayed
                            pressEnd()
                            // The page's selection may come a little later on a slow TV.
                            if (!callbacks.onLongPressReleased()) {
                                engine.view.postDelayed({ if (touch == null) callbacks.onLongPressReleased() }, 400)
                            }
                        }, LONG_PRESS_MS + 250)
                    } else {
                        lastInstantOk = if (instant) event.eventTime else 0L
                        instantX = x
                        instantY = y
                        pressEnd()
                    }
                }
            }

            else -> return false
        }
        return true
    }

    /** ▲ held in the top bar: the page scrolls up smoothly (a tap scrolls a step, see [barUp]). */
    private var barHold = false

    /**
     * ▲ in the top bar: a tap scrolls the page up by [fraction] of it; holding scrolls on
     * smoothly, speeding up like the cursor does.
     */
    fun barUp(down: Boolean, repeat: Int, fraction: Float) {
        if (!down) {
            barHold = false
            return
        }
        if (repeat > 0) return // holding is handled by the frame loop
        scrollPage(-fraction)
        holdStart = SystemClock.uptimeMillis()
        barHold = true
        startLoop()
    }

    /** Down from the top bar: the cursor appears just under the button that had the focus. */
    fun placeBelowBar(barX: Float) {
        barHold = false
        axisX.stop()
        axisY.stop()
        dirX = 0
        dirY = 0
        x = barX
        y = pageRect.top + BELOW_BAR_DP * engine.view.resources.displayMetrics.density
        clamp()
        touch()
        hover()
    }

    /** ▶❚❚ (or whatever button is assigned): arrows scroll the page instead of moving the cursor. */
    fun toggleScrollMode() {
        scrollMode = !scrollMode
        axisX.stop()
        axisY.stop()
        touch()
    }

    fun touch() {
        lastActivity = SystemClock.uptimeMillis()
    }

    private fun direction(down: Boolean, repeat: Int, dx: Int, dy: Int) {
        touch()
        if (down) {
            if (repeat > 0) return // holding is handled by the frame loop
            if (dx != 0) dirX = dx
            if (dy != 0) dirY = dy
            val now = SystemClock.uptimeMillis()
            holdStart = now
            val axis = if (dx != 0) axisX else axisY
            if (!axis.tap(dx + dy, now, speedFactor)) {
                // A first press: an immediate small step, for precision.
                if (scrollMode) wheel(dx * 120f, dy * 160f) else moveBy(dx * 8f, dy * 8f)
            }
            startLoop()
        } else {
            if (dx != 0 && dirX == dx) dirX = 0
            if (dy != 0 && dirY == dy) dirY = 0
        }
    }

    private fun startLoop() {
        if (running) return
        running = true
        lastFrameNanos = 0L
        Choreographer.getInstance().postFrameCallback(frame)
    }

    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (dirX == 0 && dirY == 0 && axisX.speed == 0f && axisY.speed == 0f && !barHold) {
                running = false
                return
            }
            val dt = if (lastFrameNanos == 0L) 0f else min((frameTimeNanos - lastFrameNanos) / 1_000_000_000f, 0.05f)
            lastFrameNanos = frameTimeNanos
            val now = SystemClock.uptimeMillis()
            if (dt > 0f) {
                val sx = axisX.advance(now, dt)
                val sy = axisY.advance(now, dt)
                if (sx != 0f || sy != 0f) {
                    touch()
                    if (scrollMode) {
                        wheel(sx, sy * 1.2f)
                    } else {
                        moveBy(sx, sy)
                        edgeScroll(abs(sy), sign(sy).toInt())
                    }
                }
            }
            val held = now - holdStart
            if (barHold && held > BAR_HOLD_MS && dt > 0f) {
                val ramp = min(1f, (held - BAR_HOLD_MS) / 900f)
                val speed = (600f + 2400f * ramp * ramp) * speedFactor
                touch()
                wheel(0f, -speed * dt)
            }
            if (held > 160 && dt > 0f && (dirX != 0 || dirY != 0)) {
                // Acceleration: from 300 to 2400 px/s over ~0.9 s of holding.
                val ramp = min(1f, (held - 160) / 900f)
                val speed = (300f + 2100f * ramp * ramp) * speedFactor
                val step = speed * min(dt, 0.05f)
                touch()
                if (scrollMode) {
                    wheel(dirX * step, dirY * step * 1.2f)
                } else {
                    moveBy(dirX * step, dirY * step)
                    edgeScroll(step)
                }
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    /** The cursor pushes against the top or bottom of the page: scroll it. */
    private fun edgeScroll(step: Float, dy: Int = dirY) {
        if (dy > 0 && y >= screen.bottom - 2f) wheel(0f, step * 1.2f)
        // Up against the top: into the top bar (where ▲ goes on scrolling the page); only
        // without one (full screen, selecting text) the page scrolls from here.
        if (dy < 0 && y <= pageRect.top + 2f && !intoBar()) wheel(0f, -step * 1.2f)
    }

    /**
     * A fresh ◀ / ▶ press with the cursor already at that edge of the screen. Not while a phone
     * swipe is still gliding the cursor there, nor while scrolling or selecting text.
     */
    private fun edgePush(down: Boolean, repeat: Int, atEdge: Boolean, dx: Int): Boolean =
        down && repeat == 0 && atEdge && !scrollMode && !selecting &&
            !axisX.streaking(dx, SystemClock.uptimeMillis())

    /** The cursor ran into the top of the page: the top bar takes over, and a held ▲ scrolls on. */
    private fun intoBar(): Boolean {
        if (selecting || scrollMode || !callbacks.onTopEdgePush()) return false
        val holding = dirY < 0
        dirX = 0
        dirY = 0
        axisX.stop()
        axisY.stop()
        topTap = 0L
        lastTopPress = 0L
        if (holding) {
            barHold = true
            holdStart = SystemClock.uptimeMillis() - BAR_HOLD_MS // no pause: scrolling goes straight on
        }
        return true
    }

    private fun moveBy(dx: Float, dy: Float) {
        x += dx
        y += dy
        clamp()
        if (selecting) callbacks.onSelectionMove(x, y) else hover()
    }

    private fun clamp() {
        if (screen.width <= 0f) return
        x = min(max(x, screen.left), screen.right - 1f)
        // The cursor stays on the page; the top bar is reached with ▲ at the top (D-pad focus there).
        val top = if (pageRect.height > 0f) pageRect.top else screen.top
        y = min(max(y, top), screen.bottom - 1f)
    }

    /** An add-on popup over the page: its view and where it is on screen. */
    var popupTarget: (() -> Pair<android.view.View, Rect>?)? = null

    /** Which web view is under the cursor, and where it is. */
    private fun targetAt(): Pair<android.view.View, Rect>? {
        val point = Offset(x, y)
        val popup = popupTarget?.invoke()
        if (popup != null && popup.second.contains(point)) return popup
        if (popup != null) return null // with a popup open, the page underneath is inactive
        return if (pageRect.contains(point)) engine.view to pageRect else null
    }

    private var touch: Triple<android.view.View, Float, Float>? = null
    private var touchDownTime = 0L

    private fun pressStart() {
        val (view, rect) = targetAt() ?: return
        val px = x - rect.left
        val py = y - rect.top
        view.requestFocus()
        touchDownTime = SystemClock.uptimeMillis()
        val t = Triple(view, px, py)
        touch = t
        view.postDelayed({ if (touch === t) callbacks.onLongPress() }, LONG_PRESS_MS)
        val downEv = MotionEvent.obtain(touchDownTime, touchDownTime, MotionEvent.ACTION_DOWN, px, py, 0).apply {
            source = InputDevice.SOURCE_TOUCHSCREEN
        }
        view.dispatchTouchEvent(downEv)
        downEv.recycle()
    }

    /** OK is being held (its key-up must still reach us, even if a menu opened meanwhile). */
    val pressing: Boolean get() = touch != null

    private fun pressEnd() {
        val (view, px, py) = touch ?: return
        touch = null
        val upEv = MotionEvent.obtain(touchDownTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, px, py, 0).apply {
            source = InputDevice.SOURCE_TOUCHSCREEN
        }
        view.dispatchTouchEvent(upEv)
        upEv.recycle()
    }

    /**
     * Mouse wheel at the cursor: scrolls whatever is under it (a dialog, a list, a popup),
     * not only the page itself.
     */
    private fun wheel(dx: Float, dy: Float) {
        val (view, rect) = targetAt() ?: run { engine.scrollBy(dx, dy); return }
        // Not on the very edge: when the cursor pushes against it, what's under it is usually
        // nothing that scrolls (a dialog's scrolling box stops short of the screen edge, e.g.
        // YouTube's cookie window), so the wheel goes a little inwards.
        val inset = EDGE_INSET_DP * view.resources.displayMetrics.density
        val px = (x - rect.left).coerceIn(min(inset, rect.width / 2), max(rect.width - inset, rect.width / 2))
        val py = (y - rect.top).coerceIn(min(inset, rect.height / 2), max(rect.height - inset, rect.height / 2))
        if (view === engine.view) {
            engine.wheel(px, py, dx, dy)
            return
        }
        val ev = wheelEvent(view.context, px, py, dx, dy)
        try { view.dispatchGenericMotionEvent(ev) } catch (_: Throwable) { } finally { ev.recycle() }
    }

    /**
     * Page buttons (channel ▲▼ & co.): scrolls by a [fraction] of the page's height whatever is
     * under the cursor (a dialog, a list), like the arrows do at the screen edge.
     */
    fun scrollPage(fraction: Float) {
        touch()
        wheel(0f, pageRect.height * fraction)
    }

    /** Starts selecting text from the word that the long press selected: move to extend, OK to finish. */
    fun beginSelection() {
        if (selecting) return
        selecting = true
        touch()
    }

    private fun finishSelection() {
        selecting = false
        callbacks.onSelectionDone()
    }

    /** Back while selecting. */
    fun cancelSelection() {
        if (!selecting) return
        selecting = false
        callbacks.onSelectionCancel()
    }

    /** Mouse hover: sites highlight links and open hover menus. */
    private fun hover() {
        if (touch != null) return
        val (view, rect) = targetAt() ?: return
        val ev = hoverEvent(x - rect.left, y - rect.top)
        try { view.dispatchGenericMotionEvent(ev) } catch (_: Throwable) { } finally { ev.recycle() }
    }

    private companion object {
        const val LONG_PRESS_MS = 450L

        /** How far from the page's edge the wheel scrolls when the cursor is at the edge. */
        const val EDGE_INSET_DP = 24f

        /** An OK press shorter than this is "instant" (down and up sent together, as phone remotes do). */
        const val INSTANT_MS = 30L

        /** Gap between a phone remote's two instant OK taps that make a long press (swipe mode). */
        val PHONE_LONG_PRESS_MS = 850L..1200L

        /** ▲ held this long in the top bar starts scrolling the page smoothly. */
        const val BAR_HOLD_MS = 300L

        /** ▲ at the top edge released sooner than this is a tap (to the top bar), not a hold. */
        const val TOP_TAP_MS = 200L

        /** Where the cursor appears under the top bar when coming down from it. */
        const val BELOW_BAR_DP = 16f

        /**
         * Presses on one axis closer than this are a streak. Phone remotes send ~4 a second,
         * and a diagonal swipe alternates the axes, so each axis sees about half of them.
         */
        const val STREAK_MS = 650L
        const val MIN_INTERVAL_MS = 150L

        /** Distance (px) per press for the 1st, 2nd, … press of a streak; the last one repeats. */
        val STREAK_STEPS = floatArrayOf(8f, 20f, 44f, 80f, 120f, 170f, 220f, 260f)

        /** How fast the speed fades once the taps stop (time constant, s). */
        const val EASE_S = 0.06f
    }
}
