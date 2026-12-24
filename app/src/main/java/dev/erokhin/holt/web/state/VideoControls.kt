package dev.erokhin.holt.web.state

import android.content.res.Resources
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.erokhin.holt.web.engine.PageHelper
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.util.Press
import dev.erokhin.holt.web.util.isOkKey

/**
 * The remote drives a full-screen video: OK plays / pauses, ◀ ▶ seek (held, like YouTube's: the
 * time to go to runs on at the top, and the video goes there once let go). ▲ ▼ bring the cursor back
 * (for the player's own buttons: quality, subtitles, …); once the cursor rests a few seconds, the
 * buttons drive the video again.
 *
 * Video controls ([toggle]: the menu, the long-press menu or a remote button) do the same on a
 * normal page, e.g. to skip an ad that covers the player's own buttons before full screen.
 * There ▲ ▼, Back or the same button give the cursor back.
 */
class VideoControls(
    private val helper: PageHelper,
    private val browser: BrowserController,
    private val nav: Navigator,
    private val cursor: CursorController,
    private val res: () -> Resources,
) {
    /** ▲ ▼ gave the buttons to the cursor. */
    var cursorMode by mutableStateOf(false)
        private set

    /** Video controls on a page that isn't full screen. */
    var pageMode by mutableStateOf(false)
        private set

    /** The buttons can drive a video: full screen, or Video controls turned on. */
    private val on: Boolean get() = browser.fullScreen || pageMode

    /** What the video did (paused, the time after a seek), shown at the top for a moment. */
    var status by mutableStateOf<String?>(null)
        private set
    var statusUntil by mutableLongStateOf(0L)
        private set

    /** Where the video is or goes, along all of it: a bar under [status] (null: its length isn't known). */
    var bar by mutableStateOf<VideoSeek.SeekBar?>(null)
        private set

    /** The controls' hint, shown for a while after a video goes full screen. */
    var hintUntil by mutableLongStateOf(0L)
        private set

    /** ◀ ▶: seeking the video (its time to go to, its steps, its commit). */
    val seek = VideoSeek(media = { action, delta -> helper.media(action, delta, full = browser.fullScreen) }).apply {
        onStep = { hintUntil = 0L }
        onPreview = { text, bar -> show(text, bar) }
    }

    /** A time a seeking stops at on its way (see [VideoSeek.snapPoint]). */
    var snapPoint: () -> Double?
        get() = seek.snapPoint
        set(value) {
            seek.snapPoint = value
        }

    /** A seeking sent the video somewhere. */
    var onSeeked: () -> Unit
        get() = seek.onSeeked
        set(value) {
            seek.onSeeked = value
        }

    init {
        helper.mediaListener = ::onState
    }

    /** The buttons drive the video now (the cursor is hidden). */
    fun active(now: Long = SystemClock.uptimeMillis()): Boolean =
        on && nav.overlay == Overlay.NONE && !(cursorMode && !cursor.idle(now))

    /**
     * The Video controls button: on a normal page turns them on or off; full screen, switches
     * between the video and the cursor (like ▲ ▼, and back without waiting).
     */
    fun toggle() {
        val now = SystemClock.uptimeMillis()
        when {
            browser.fullScreen -> if (active(now)) giveToCursor() else {
                cursorMode = false
                helper.media("state")
            }
            pageMode -> stop()
            else -> {
                pageMode = true
                cursorMode = false
                status = null
                seek.newSum()
                hintUntil = now + HINT_MS
                // Is there a video at all? "None" turns it off again (see onState).
                helper.media("state", full = false)
            }
        }
    }

    /**
     * Video controls on (the menu's Mode row): on a page they turn on; full screen, the buttons go
     * to the video, however long the cursor has been still.
     */
    fun start() {
        if (browser.fullScreen) {
            cursorMode = false
            helper.media("state")
        } else if (!pageMode) {
            toggle()
        }
    }

    /** Video controls off: the cursor drives the page again. */
    fun stop() {
        if (!pageMode) return
        seek.commit()
        pageMode = false
        hintUntil = 0L
        status = null
        cursor.touch()
    }

    private fun giveToCursor() {
        cursorMode = true
        hintUntil = 0L
        cursor.touch()
    }

    fun onFullScreen(fullScreen: Boolean) {
        pageMode = false
        cursorMode = false
        status = null
        // Out of full screen, the same video on the page: a seeking not let go yet goes there now
        // (and plays on if it paused for it). Into full screen, maybe another video: it's dropped.
        seek.reset(fullScreen)
        hintUntil = if (fullScreen) SystemClock.uptimeMillis() + HINT_MS else 0L
    }

    /** Returns true if the key went to the video (full screen, or Video controls on: see state/CursorModes). */
    fun onKey(press: Press): Boolean {
        if (!on || nav.overlay != Overlay.NONE) return false
        val now = SystemClock.uptimeMillis()
        if (cursorMode) {
            if (!cursor.idle(now)) return false
            cursorMode = false
        }
        val code = press.code
        when {
            isOkKey(code) || code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || code == KeyEvent.KEYCODE_MEDIA_PLAY ||
                code == KeyEvent.KEYCODE_MEDIA_PAUSE
            -> if (press.down && press.repeat == 0) {
                hintUntil = 0L
                helper.media("toggle", full = browser.fullScreen)
            }

            code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_MEDIA_REWIND ||
                code == KeyEvent.KEYCODE_DPAD_RIGHT || code == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
            -> seek.onKey(press, back = code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_MEDIA_REWIND)

            code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN -> {
                // The cursor takes over, from where it was; this key already moves it. On a
                // normal page that ends Video controls; full screen, resting gives them back.
                if (browser.fullScreen) giveToCursor() else stop()
                return false
            }

            else -> return false
        }
        return true
    }

    private fun onState(state: PageHelper.MediaState?) {
        if (state == null) {
            if (pageMode && !browser.fullScreen) {
                stop()
                show(res().getString(R.string.video_no_video))
                return
            }
            if (!browser.fullScreen) return
            // Full screen, but not a video we can reach (or no video at all): the cursor it is.
            cursorMode = true
            cursor.touch()
            show(res().getString(R.string.video_cant_control))
            return
        }
        seek.onState(state)?.let { (text, bar) -> show(text, bar) }
    }

    private fun show(text: String, bar: VideoSeek.SeekBar? = null) {
        this.bar = bar
        status = text
        statusUntil = SystemClock.uptimeMillis() + STATUS_MS
    }

    private companion object {
        const val STATUS_MS = 2500L
        const val HINT_MS = 6000L
    }
}
