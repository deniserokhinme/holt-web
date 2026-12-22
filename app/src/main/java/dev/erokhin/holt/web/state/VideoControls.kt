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
import dev.erokhin.holt.web.input.CursorController
import dev.erokhin.holt.web.util.OK_KEYS
import kotlin.math.abs
import dev.erokhin.holt.web.util.clockText

/**
 * The remote drives a full-screen video: OK plays / pauses, ◀ ▶ seek. ▲ ▼ bring the cursor back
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

    /** The controls' hint, shown for a while after a video goes full screen. */
    var hintUntil by mutableLongStateOf(0L)
        private set

    private var seekSum = 0
    private var lastSeek = 0L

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
                seekSum = 0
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
        seekSum = 0
        hintUntil = if (fullScreen) SystemClock.uptimeMillis() + HINT_MS else 0L
    }

    /** Returns true if the key went to the video. */
    fun onKey(event: KeyEvent): Boolean {
        if (!on || nav.overlay != Overlay.NONE) return false
        val now = SystemClock.uptimeMillis()
        if (cursorMode) {
            if (!cursor.idle(now)) return false
            cursorMode = false
        }
        val down = event.action == KeyEvent.ACTION_DOWN
        when (event.keyCode) {
            in OK_KEYS,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE,
            -> if (down && event.repeatCount == 0) {
                hintUntil = 0L
                helper.media("toggle", full = browser.fullScreen)
            }

            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND,
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
            -> if (down && (event.repeatCount == 0 || now - lastSeek >= REPEAT_MS)) {
                val back = event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT || event.keyCode == KeyEvent.KEYCODE_MEDIA_REWIND
                val step = if (back) -SEEK_S else SEEK_S
                if (now > statusUntil || (seekSum < 0) != back) seekSum = 0
                seekSum += step
                lastSeek = now
                hintUntil = 0L
                helper.media("seek", step.toDouble(), full = browser.fullScreen)
            }

            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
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
        val time = clock(state.time) + if (state.duration > 0) " / ${clock(state.duration)}" else ""
        val seek = if (seekSum != 0 && SystemClock.uptimeMillis() - lastSeek < 1500) {
            (if (seekSum > 0) "▶▶ +" else "◀◀ −") + "${abs(seekSum)} s  ·  "
        } else ""
        show(seek + (if (state.paused) "❚❚  " else "▶  ") + time)
    }

    private fun show(text: String) {
        status = text
        statusUntil = SystemClock.uptimeMillis() + STATUS_MS
    }

    private fun clock(seconds: Double): String = clockText(seconds)

    private companion object {
        const val SEEK_S = 10
        const val REPEAT_MS = 250L
        const val STATUS_MS = 2500L
        const val HINT_MS = 6000L
    }
}
