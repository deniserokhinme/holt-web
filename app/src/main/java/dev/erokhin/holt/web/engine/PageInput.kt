package dev.erokhin.holt.web.engine

import android.graphics.Matrix
import android.graphics.PointF
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.inputmethod.EditorInfo
import org.mozilla.geckoview.PanZoomController
import org.mozilla.geckoview.ScreenLength

// Input that the app sends into the page on screen: scrolling, coordinates, keyboard shortcuts.

fun BrowserEngine.scrollBy(dx: Float, dy: Float) {
    session.panZoomController.scrollBy(
        ScreenLength.fromPixels(dx.toDouble()),
        ScreenLength.fromPixels(dy.toDouble()),
        PanZoomController.SCROLL_BEHAVIOR_AUTO,
    )
}

/** Scrolls by a fraction of the visible page height (channel / page buttons). */
fun BrowserEngine.scrollPage(fraction: Float) {
    session.panZoomController.scrollBy(
        ScreenLength.zero(),
        ScreenLength.fromVisualViewportHeight(fraction.toDouble()),
        PanZoomController.SCROLL_BEHAVIOR_SMOOTH,
    )
}

/**
 * Mouse-wheel scroll at a point of the page (view coordinates). Unlike [scrollBy] this scrolls
 * whatever is under the point: a dialog, a side list, a popup that doesn't fit the screen.
 */
fun BrowserEngine.wheel(px: Float, py: Float, dx: Float, dy: Float) {
    val ev = wheelEvent(view.context, px, py, dx, dy)
    try {
        if (!view.dispatchGenericMotionEvent(ev)) scrollBy(dx, dy)
    } catch (_: Throwable) {
        scrollBy(dx, dy)
    } finally {
        ev.recycle()
    }
}

/** A mouse-wheel event at (px, py) scrolling by (dx, dy) pixels. */
fun wheelEvent(context: android.content.Context, px: Float, py: Float, dx: Float, dy: Float): MotionEvent {
    val factor = ViewConfiguration.get(context).scaledVerticalScrollFactor
    val t = SystemClock.uptimeMillis()
    return MotionEvent.obtain(
        t, t, MotionEvent.ACTION_SCROLL, 1, mousePointer(),
        arrayOf(MotionEvent.PointerCoords().apply {
            x = px
            y = py
            setAxisValue(MotionEvent.AXIS_VSCROLL, -dy / factor)
            setAxisValue(MotionEvent.AXIS_HSCROLL, dx / factor)
        }),
        0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0,
    )
}

/** A mouse pointer moving over (px, py): sites highlight links and open hover menus. */
fun hoverEvent(px: Float, py: Float): MotionEvent {
    val t = SystemClock.uptimeMillis()
    return MotionEvent.obtain(
        t, t, MotionEvent.ACTION_HOVER_MOVE, 1, mousePointer(),
        arrayOf(MotionEvent.PointerCoords().apply {
            x = px
            y = py
            pressure = 0f
            size = 1f
        }),
        0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0,
    )
}

private fun mousePointer() = arrayOf(MotionEvent.PointerProperties().apply {
    id = 0
    toolType = MotionEvent.TOOL_TYPE_MOUSE
})

/** GeckoView coordinates → the page's CSS (client) coordinates, as content scripts use them. */
fun BrowserEngine.viewToClient(x: Float, y: Float): PointF {
    val m = Matrix()
    session.getClientToSurfaceMatrix(m)
    val inverse = Matrix()
    m.invert(inverse)
    val pts = floatArrayOf(x, y)
    inverse.mapPoints(pts)
    return PointF(pts[0], pts[1])
}

/** Ctrl+C on the page: copies the selected text to the clipboard. */
fun BrowserEngine.copySelection() {
    val t = SystemClock.uptimeMillis()
    val meta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
    view.dispatchKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_C, 0, meta))
    view.dispatchKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_C, 0, meta))
}

/** Types [text] into the focused field on the page, as if it came from the keyboard. */
fun BrowserEngine.typeText(text: String, done: (Boolean) -> Unit) {
    view.requestFocus()
    // Give the page a moment to get focus back from our menu.
    view.postDelayed({
        val ic = view.onCreateInputConnection(EditorInfo())
        done(ic != null && ic.commitText(text, 1))
    }, 200)
}
