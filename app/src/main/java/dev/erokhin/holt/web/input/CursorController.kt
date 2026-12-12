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
import kotlin.math.max
import kotlin.math.min

/**
 * The cursor on web pages, driven by the remote's arrows and OK.
 *
 * - A short press moves 8 px (to hit small links); holding accelerates across the screen in about a second.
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

        /** The cursor is at the right edge and ▶ was pressed again. */
        fun onRightEdgePush()

        /** Cursor at the top of a page that's scrolled to the top, and ▲ pressed: go to the top bar. */
        fun onTopEdgePush() {}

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
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> direction(down, event.repeatCount, -1, 0)
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (down && event.repeatCount == 0 && !scrollMode && x >= screen.right - 2f) {
                    callbacks.onRightEdgePush()
                    return true
                }
                direction(down, event.repeatCount, 1, 0)
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                if (down && event.repeatCount == 0 && !scrollMode && !selecting && y <= pageRect.top + 2f) {
                    val now = SystemClock.uptimeMillis()
                    val atTop = engine.current.scrollY <= 0
                    // At the top of the page (or ▲ twice quickly) the top bar takes over.
                    if (atTop || now - lastTopPress < 600) {
                        lastTopPress = 0L
                        callbacks.onTopEdgePush()
                        return true
                    }
                    lastTopPress = now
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
                        pressStart()
                    }
                } else {
                    pressed = false
                    pressEnd()
                }
            }

            else -> return false
        }
        return true
    }

    /** ▶❚❚ (or whatever button is assigned): arrows scroll the page instead of moving the cursor. */
    fun toggleScrollMode() {
        scrollMode = !scrollMode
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
            holdStart = SystemClock.uptimeMillis()
            // An immediate small step, for precision.
            if (scrollMode) wheel(dx * 120f, dy * 160f) else moveBy(dx * 8f, dy * 8f)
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
            if (dirX == 0 && dirY == 0) {
                running = false
                return
            }
            val dt = if (lastFrameNanos == 0L) 0f else (frameTimeNanos - lastFrameNanos) / 1_000_000_000f
            lastFrameNanos = frameTimeNanos
            val held = SystemClock.uptimeMillis() - holdStart
            if (held > 160 && dt > 0f) {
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
    private fun edgeScroll(step: Float) {
        if (dirY > 0 && y >= screen.bottom - 2f) wheel(0f, step * 1.2f)
        if (dirY < 0 && y <= pageRect.top + 2f) wheel(0f, -step * 1.2f)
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
    }
}
