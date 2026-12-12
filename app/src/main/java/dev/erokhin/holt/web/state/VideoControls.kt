package dev.erokhin.holt.web.state

import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.erokhin.holt.web.engine.PageHelper
import dev.erokhin.holt.web.input.CursorController
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The remote drives a full-screen video: OK plays / pauses, ◀ ▶ seek. ▲ ▼ bring the cursor back
 * (for the player's own buttons: quality, subtitles, …); once the cursor rests a few seconds, the
 * buttons drive the video again.
 */
class VideoControls(
    private val helper: PageHelper,
    private val browser: BrowserController,
    private val nav: Navigator,
    private val cursor: CursorController,
) {
    /** ▲ ▼ gave the buttons to the cursor. */
    var cursorMode by mutableStateOf(false)
        private set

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
        browser.fullScreen && nav.overlay == Overlay.NONE && !(cursorMode && !cursorResting(now))

    fun onFullScreen(fullScreen: Boolean) {
        cursorMode = false
        status = null
        seekSum = 0
        hintUntil = if (fullScreen) SystemClock.uptimeMillis() + HINT_MS else 0L
    }

    /** Returns true if the key went to the video. */
    fun onKey(event: KeyEvent): Boolean {
        if (!browser.fullScreen || nav.overlay != Overlay.NONE) return false
        val now = SystemClock.uptimeMillis()
        if (cursorMode) {
            if (!cursorResting(now)) return false
            cursorMode = false
        }
        val down = event.action == KeyEvent.ACTION_DOWN
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE,
            -> if (down && event.repeatCount == 0) {
                hintUntil = 0L
                helper.media("toggle")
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
                helper.media("seek", step.toDouble())
            }

            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                // The cursor takes over, from where it was; this key already moves it.
                cursorMode = true
                hintUntil = 0L
                cursor.touch()
                return false
            }

            else -> return false
        }
        return true
    }

    private fun cursorResting(now: Long) = now - cursor.lastActivity > CURSOR_REST_MS

    private fun onState(state: PageHelper.MediaState?) {
        if (state == null) {
            // Full screen, but not a video we can reach (or no video at all): the cursor it is.
            cursorMode = true
            cursor.touch()
            show("This player can't be controlled with the buttons · use the cursor")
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

    private fun clock(seconds: Double): String {
        val s = seconds.roundToInt().coerceAtLeast(0)
        val h = s / 3600
        val m = s / 60 % 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
    }

    private companion object {
        const val SEEK_S = 10
        const val REPEAT_MS = 250L
        const val CURSOR_REST_MS = 4000L
        const val STATUS_MS = 2500L
        const val HINT_MS = 6000L
    }
}
