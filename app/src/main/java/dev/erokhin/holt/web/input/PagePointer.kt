package dev.erokhin.holt.web.input

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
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
 * What the cursor does to the web view under it: a finger press, mouse hover and the mouse wheel.
 * The view is the page, or an add-on popup over it ([popupTarget]). [position] is the cursor in
 * root-screen pixels, [pageRect] where the page is on screen.
 */
internal class PagePointer(
    private val engine: BrowserEngine,
    private val position: () -> Offset,
    private val pageRect: () -> Rect,
) {
    /** An add-on popup over the page: its view and where it is on screen. */
    var popupTarget: (() -> Pair<View, Rect>?)? = null

    /** Scrolls the popup as a whole (when it's taller than the screen); returns how far it moved. */
    var popupScroller: ((Float) -> Float)? = null

    /** The press being held: the view and where in it. */
    private var press: Press? = null

    private class Press(val view: View, val x: Float, val y: Float, val downTime: Long)

    /** A finger is down on the page (OK is held). */
    val pressing: Boolean get() = press != null

    /** Identifies the current press, to tell later whether it's still the same one. */
    val currentPress: Any? get() = press

    /** Which web view is under the cursor, and where it is. */
    private fun target(): Pair<View, Rect>? {
        val point = position()
        val popup = popupTarget?.invoke()
        if (popup != null && popup.second.contains(point)) return popup
        if (popup != null) return null // with a popup open, the page underneath is inactive
        val page = pageRect()
        return if (page.contains(point)) engine.view to page else null
    }

    /** Finger down under the cursor; [onLongPress] runs if it's still down after [longPressMs]. */
    fun down(longPressMs: Long, onLongPress: () -> Unit) {
        val (view, rect) = target() ?: return
        val point = position()
        val p = Press(view, point.x - rect.left, point.y - rect.top, SystemClock.uptimeMillis())
        view.requestFocus()
        press = p
        view.postDelayed({ if (press === p) onLongPress() }, longPressMs)
        dispatch(p, MotionEvent.ACTION_DOWN, p.downTime)
    }

    /** Finger up, where it went down. */
    fun up() {
        val p = press ?: return
        press = null
        dispatch(p, MotionEvent.ACTION_UP, SystemClock.uptimeMillis())
    }

    private fun dispatch(p: Press, action: Int, time: Long) {
        val ev = MotionEvent.obtain(p.downTime, time, action, p.x, p.y, 0).apply {
            source = InputDevice.SOURCE_TOUCHSCREEN
        }
        p.view.dispatchTouchEvent(ev)
        ev.recycle()
    }

    /** Mouse hover: sites highlight links and open hover menus. Not while a finger is down. */
    fun hover() {
        if (press != null) return
        val (view, rect) = target() ?: return
        val point = position()
        val ev = hoverEvent(point.x - rect.left, point.y - rect.top)
        try { view.dispatchGenericMotionEvent(ev) } catch (_: Throwable) { } finally { ev.recycle() }
    }

    /**
     * Mouse wheel at the cursor: scrolls whatever is under it (a dialog, a list, a popup),
     * not only the page itself.
     */
    fun wheel(dx: Float, wheelDy: Float) {
        val (view, rect) = target() ?: run { engine.scrollBy(dx, wheelDy); return }
        var dy = wheelDy
        // A popup taller than the screen moves first, then what's inside it (uBlock's lists).
        if (view !== engine.view && dy != 0f) {
            dy -= popupScroller?.invoke(dy) ?: 0f
            if (dx == 0f && dy == 0f) return
        }
        // Not on the very edge: when the cursor pushes against it, what's under it is usually
        // nothing that scrolls (a dialog's scrolling box stops short of the screen edge, e.g.
        // YouTube's cookie window), so the wheel goes a little inwards.
        val point = position()
        val inset = EDGE_INSET_DP * view.resources.displayMetrics.density
        val px = (point.x - rect.left).coerceIn(min(inset, rect.width / 2), max(rect.width - inset, rect.width / 2))
        val py = (point.y - rect.top).coerceIn(min(inset, rect.height / 2), max(rect.height - inset, rect.height / 2))
        if (view === engine.view) {
            engine.wheel(px, py, dx, dy)
            return
        }
        val ev = wheelEvent(view.context, px, py, dx, dy)
        try { view.dispatchGenericMotionEvent(ev) } catch (_: Throwable) { } finally { ev.recycle() }
    }

    private companion object {
        /** How far from the page's edge the wheel scrolls when the cursor is at the edge. */
        const val EDGE_INSET_DP = 24f
    }
}
