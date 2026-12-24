package dev.erokhin.holt.web.state

import android.view.KeyEvent
import dev.erokhin.holt.web.input.CursorController
import dev.erokhin.holt.web.input.Press
import dev.erokhin.holt.web.util.isOkKey

// The cursor's four temporary modes (see [CursorMode]). Each says only what its own keys do;
// what it leaves to the cursor (the arrows, mostly) moves the cursor as usual, which reads the
// mode's flag where it matters (scrolling instead of moving, dragging the selection).

/**
 * Select text: the arrows drag the selection (the cursor does that, see [CursorController.selecting]),
 * OK finishes it (the menu with "Copy" opens), Back cancels it.
 */
class SelectMode(private val cursor: CursorController, private val begin: () -> Unit) : CursorMode(Mode.SELECT) {
    override val on get() = cursor.selecting
    override fun start() = begin()
    override fun stop() = cursor.cancelSelection()

    override fun onKey(press: Press): Boolean {
        if (!isOkKey(press.code)) return false
        // A finger still on the page from before is let go by the cursor first.
        if (!press.down && cursor.pressed) return false
        if (press.down && press.repeat == 0) cursor.finishSelection()
        return true
    }
}

/** Zoom: ▲ ▶ bigger, ▼ ◀ smaller (held: on and on), OK back to the cursor. */
class ZoomMode(private val page: PageTools) : CursorMode(Mode.ZOOM) {
    override val on get() = page.zoomMode
    override fun start() = page.startZoomMode()
    override fun stop() = page.stopZoomMode()

    override fun onKey(press: Press): Boolean {
        val code = press.code
        when {
            code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_RIGHT ->
                if (press.down) page.stepZoom(PageTools.ZOOM_STEP, press.repeat > 0)
            code == KeyEvent.KEYCODE_DPAD_DOWN || code == KeyEvent.KEYCODE_DPAD_LEFT ->
                if (press.down) page.stepZoom(-PageTools.ZOOM_STEP, press.repeat > 0)
            // OK leaves on its key-up, so the page doesn't get the rest of the press.
            isOkKey(code) -> if (!press.down) leave()
            else -> return false
        }
        return true
    }
}

/**
 * Video controls on a page that isn't full screen: OK plays / pauses, ◀ ▶ seek, ▲ ▼ give the
 * buttons back to the cursor (see [VideoControls.onKey]; full screen they work without the mode).
 */
class VideoMode(private val video: VideoControls) : CursorMode(Mode.VIDEO) {
    override val on get() = video.pageMode
    override fun start() = video.start()
    override fun stop() = video.stop()
    override fun onKey(press: Press) = video.onKey(press)
}

/** Scroll: the arrows scroll the page and the cursor is hidden (the cursor does that); OK back to the cursor. */
class ScrollMode(private val cursor: CursorController) : CursorMode(Mode.SCROLL) {
    override val on get() = cursor.scrollMode
    override fun start() = cursor.switchScrollMode(true)
    override fun stop() = cursor.switchScrollMode(false)

    override fun onKey(press: Press): Boolean {
        if (!isOkKey(press.code)) return false
        // A finger still on the page from before is let go by the cursor first.
        if (!press.down && cursor.pressed) return false
        if (!press.down) leave()
        return true
    }
}
