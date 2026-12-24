package dev.erokhin.holt.web.state

import android.content.res.Resources
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.erokhin.holt.web.engine.PageHelper
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.input.CursorController
import dev.erokhin.holt.web.input.Press
import dev.erokhin.holt.web.input.Timing
import dev.erokhin.holt.web.util.isOkKey
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import dev.erokhin.holt.web.util.clockText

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
    var bar by mutableStateOf<SeekBar?>(null)
        private set

    /**
     * [time]: where it goes while [seeking], else where it is; [from]: where the seeking started,
     * where the video stands meanwhile (NaN: none); [duration]: all of it (s); [paused]: null while
     * seeking (it stands still for it); [mark]: where it stopped last time, while "Continue from …?"
     * is up (NaN: none).
     */
    data class SeekBar(
        val time: Double,
        val from: Double,
        val duration: Double,
        val seeking: Boolean,
        val paused: Boolean? = null,
        val mark: Double = Double.NaN,
    ) {
        /** Where the video is: on the bar's left. */
        val at: Double get() = if (seeking && !from.isNaN()) from else time
    }

    /** The controls' hint, shown for a while after a video goes full screen. */
    var hintUntil by mutableLongStateOf(0L)
        private set

    /** Seeks are being summed up (shown at the top); off: the next seek starts a new sum. */
    private var summing = false

    /** The last seek went back (◀). */
    private var seekBack = false
    private var lastSeek = 0L

    /** Seeks so far in the seeking under way (◀ or ▶ held, or a phone's taps one way): its steps grow with it. */
    private var seekCount = 0

    /** Quick taps of a remote's button one way in a row: they grow gently ([tapStep]). */
    private var tapCount = 0

    /** The last ◀ ▶ let go: when, which way, how long it was held (an instant one: a phone's). */
    private var upAt = 0L
    private var upBack = false
    private var upHeld = 0L
    private var upInstant = false

    /**
     * The video's time where the sum started (NaN: not known yet; it's asked for as the sum
     * starts). The time to go to is this plus [seekOffset], within the video.
     */
    private var seekFrom = Double.NaN

    /**
     * The video's length (s; 0: not known), from its answers: one without it (an ad answering, the
     * video still loading) doesn't forget it, so the bar stays; another video does (onFullScreen).
     */
    private var duration = 0.0

    /** Where the sum goes, from [seekFrom] (s, back is negative): shown while held. */
    private var seekOffset = 0.0

    /** How much of [seekOffset] the video has been sent (it seeks once the seeking is let go). */
    private var seekSent = 0.0

    /** A seeking began: the video pauses at the next answer if it plays (as YouTube's does). */
    private var pauseWanted = false

    /** The seeking paused the video: it plays on once it's let go. */
    private var resumeAfter = false

    private val handler = Handler(Looper.getMainLooper())

    /**
     * The video goes to the time shown a moment after the seeking stops: a phone's taps or a
     * remote's quick ones may go on, and an IR remote's hold may come back (see [onSeekKey]).
     */
    private val commitLater = Runnable { commitSeek() }

    /**
     * A time a seeking stops at on its way, for a step (Continue watching's: where it stopped last
     * time, while it offers to go there); null: none.
     */
    var snapPoint: () -> Double? = { null }

    /** [snapPoint] as the sum began: it stays for the whole seeking, though the offer runs out. */
    private var sumMark = Double.NaN

    /** A seeking sent the video somewhere. */
    var onSeeked: () -> Unit = {}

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
                summing = false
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
        commitSeek()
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
        if (!fullScreen) commitSeek() else handler.removeCallbacks(commitLater)
        duration = 0.0
        summing = false
        pauseWanted = false
        resumeAfter = false
        seekFrom = Double.NaN
        seekOffset = 0.0
        seekSent = 0.0
        seekCount = 0
        tapCount = 0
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
            -> onSeekKey(press, now, back = code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_MEDIA_REWIND)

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

    private enum class Seek { TAP, HOLD, PHONE }

    /**
     * ◀ ▶ down or up. Held, its repeats go by the marks ([seekTotal]); pressed anew, a quick tap
     * after another one the same way grows gently ([tapStep]), to correct by; a phone's instant
     * taps (it can't hold: held, it taps every ~350 ms) go by the marks too.
     *
     * An IR remote's hold may come in pieces (~0.7 s down, ~45 ms up, down again): a press right
     * after a long one the same way goes on with it. So the video goes there a moment after it's
     * let go ([SPLIT_MS]; after a tap, [TAP_GAP_MS], as more taps may come).
     */
    private fun onSeekKey(press: Press, now: Long, back: Boolean) {
        if (press.down) {
            if (press.repeat > 0) {
                if (now - lastSeek >= SEEK_EVERY_MS) seekOnce(now, back, Seek.HOLD)
            } else if (back == upBack && upHeld >= SPLIT_HOLD_MS && now - upAt <= SPLIT_MS) {
                // The same hold, broken up by the IR receiver.
                handler.removeCallbacks(commitLater)
                if (now - lastSeek >= SEEK_EVERY_MS) seekOnce(now, back, Seek.HOLD)
                else handler.postDelayed(commitLater, SEEK_GAP_MS)
            } else {
                seekOnce(now, back, if (upInstant) Seek.PHONE else Seek.TAP)
            }
            return
        }
        upAt = now
        upBack = back
        upHeld = press.heldMs
        upInstant = press.heldMs < Timing.INSTANT
        // A phone's instant tap waits for its next one: [seekOnce] set [commitLater] off already.
        if (upInstant) return
        handler.removeCallbacks(commitLater)
        handler.postDelayed(commitLater, if (press.heldMs >= SPLIT_HOLD_MS) SPLIT_MS else TAP_GAP_MS)
    }

    /**
     * One step of a seeking (see [onSeekKey] for how far). Only the time to go to changes (shown
     * at the top); the video goes there once it's let go ([commitSeek]), so it doesn't load at
     * every step.
     */
    private fun seekOnce(now: Long, back: Boolean, kind: Seek) {
        val same = summing && seekCount > 0 && seekBack == back
        val step = when (kind) {
            Seek.HOLD -> {
                seekCount++
                tapCount = 0
                seekStep(seekCount, duration)
            }
            Seek.PHONE -> {
                seekCount = if (same && now - lastSeek <= SEEK_GAP_MS) seekCount + 1 else 1
                seekStep(seekCount, duration)
            }
            Seek.TAP -> {
                // A new press: held on, its repeats start the marks over (5 s, 5 s, 15 s, …).
                seekCount = 1
                val quick = same && tapCount > 0 && upBack == back && upHeld < SPLIT_HOLD_MS &&
                    now - upAt <= TAP_GAP_MS
                tapCount = if (quick) tapCount + 1 else 1
                tapStep(tapCount)
            }
        }
        val goingOn = kind == Seek.HOLD || seekCount > 1 || tapCount > 1
        // The sum starts over only once it's gone from the screen: back and forth, it's where
        // the video goes from where it was (▶ too far, then ◀: +3:00, +2:40).
        val newSum = !summing || now - lastSeek > SEEK_SHOWN_MS
        // (A seeking still waiting to be sent goes first, and plays on if it paused.)
        if (newSum) commitSeek()
        // A seeking begins: the video stands still while the time to go to runs (see onState).
        if (!goingOn && !resumeAfter) pauseWanted = true
        if (newSum) {
            summing = true
            sumMark = snapPoint() ?: Double.NaN
            seekFrom = Double.NaN
            seekOffset = 0.0
            seekSent = 0.0
            // Where is it now? (Asked before any seek, so the first answer is the time before.)
            helper.media("state", full = browser.fullScreen)
        } else if (pauseWanted) {
            // Is it playing? (A correction after the video went on.)
            helper.media("state", full = browser.fullScreen)
        }
        seekOffset = snap(seekOffset, clampOffset(seekOffset + step * if (back) -1 else 1))
        seekBack = back
        lastSeek = now
        hintUntil = 0L
        showPreview()
        handler.removeCallbacks(commitLater)
        handler.postDelayed(commitLater, SEEK_GAP_MS)
    }

    /**
     * The seeking is let go: the video goes to the time shown. To that very time, once it's known:
     * the video played on while the button was held, so "that much further" would land further.
     */
    private fun commitSeek() {
        handler.removeCallbacks(commitLater)
        pauseWanted = false
        val delta = seekOffset - seekSent
        if (delta != 0.0) {
            seekSent = seekOffset
            if (seekFrom.isNaN()) {
                // Where it was isn't known yet: by that much, from where it is. The sum starts
                // over from there, so an answer coming after this (the time after the seek) isn't
                // gone past by this seek again.
                helper.media("seek", delta, full = browser.fullScreen)
                seekOffset = 0.0
                seekSent = 0.0
            } else {
                helper.media("seekTo", seekFrom + seekOffset, full = browser.fullScreen)
            }
            onSeeked()
        }
        // Paused for the seeking: it plays on from there.
        if (resumeAfter) {
            resumeAfter = false
            helper.media("play", full = browser.fullScreen)
        }
    }

    /**
     * A step from offset [old] to [new] that would pass [snapPoint] stops on it (the next one goes
     * on past it): letting go there goes on from where it stopped last time.
     */
    private fun snap(old: Double, new: Double): Double {
        val p = sumMark
        if (p.isNaN() || seekFrom.isNaN()) return new
        return if (snapsAt(seekFrom + old, seekFrom + new, p)) p - seekFrom else new
    }

    /** The offset kept within the video, once where it is is known. */
    private fun clampOffset(offset: Double): Double {
        if (seekFrom.isNaN()) return offset
        val end = if (duration > 0) duration else Double.MAX_VALUE
        return (seekFrom + offset).coerceIn(0.0, end) - seekFrom
    }

    /** While held: "▶▶ +16:00  ·  → 1:15:00 / 2:30:00" (the time once it's known). */
    private fun showPreview() {
        val to = if (seekFrom.isNaN()) "" else "→ " + clock(seekFrom + seekOffset) +
            if (duration > 0) " / ${clock(duration)}" else ""
        // Where the video is isn't known yet (its answer comes in a moment, then this again):
        // nothing shown till then, so the bar comes up without a note before it.
        if (seekFrom.isNaN()) return
        val bar = if (duration <= 0) null else SeekBar(seekFrom + seekOffset, seekFrom, duration, seeking = true, mark = sumMark)
        show(seekText(seekOffset, seekBack) + to, bar)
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
        duration = state.duration
        val time = clock(state.time) + if (state.duration > 0) " / ${clock(state.duration)}" else ""
        val seeking = summing && SystemClock.uptimeMillis() - lastSeek < SEEK_SHOWN_MS
        if (seeking && seekFrom.isNaN()) {
            // The answer to "where is it now?", asked as the sum started: the time before it.
            seekFrom = state.time
            // Steps taken before the answer came: they stop at the mark too.
            seekOffset = snap(0.0, clampOffset(seekOffset))
        }
        // Still held, and the video plays: it pauses until the seeking is let go. (Let go
        // already, a single press: no pause.)
        if (pauseWanted && seekOffset != seekSent) {
            pauseWanted = false
            if (!state.paused) {
                resumeAfter = true
                helper.media("pause", full = browser.fullScreen)
            }
        }
        // Still held: the time to go to stays up, not the time the video is at.
        if (seeking && seekOffset != seekSent) {
            showPreview()
            return
        }
        val seek = if (seeking) seekText(state.time - seekFrom, seekBack) else ""
        val bar = if (state.duration > 0) {
            SeekBar(
                state.time, if (seeking) seekFrom else Double.NaN, state.duration, seeking = false, paused = state.paused,
                mark = if (seeking) sumMark else snapPoint() ?: Double.NaN,
            )
        } else null
        show(seek + (if (state.paused) "❚❚  " else "▶  ") + time, bar)
    }

    private fun show(text: String, bar: SeekBar? = null) {
        this.bar = bar
        status = text
        statusUntil = SystemClock.uptimeMillis() + STATUS_MS
    }

    /**
     * "▶▶ +40 s", "◀◀ +2:30": the arrow is the way being pressed ([back]), the sum how far the
     * video goes from where it was ([jump], s), so a correction back after going far forward
     * shows ◀◀ with the sum still +.
     */
    private fun seekText(jump: Double, back: Boolean): String {
        val s = abs(jump).roundToInt()
        val sign = if (s == 0) "" else if (jump < 0) "−" else "+"
        return (if (back) "◀◀ " else "▶▶ ") + sign + (if (s >= 60) clock(s.toDouble()) else "$s s") + "  ·  "
    }

    private fun clock(seconds: Double): String = clockText(seconds)

    companion object {
        /**
         * How far a seeking has gone (s) after each of its seeks: round marks to let go at, its
         * steps growing evenly (5, 5, 5, 15, 15, 15, 30, 30, 60, 60, 120, 120, 240). Then for an
         * episode its last step again at each seek (16, 20, 24 min, …): growing on would skip past
         * too fast to let go in time; a long film's grows on a little more ([seekMaxStep]).
         */
        private val SEEK_TOTALS = longArrayOf(5, 10, 15, 30, 45, 60, 90, 120, 180, 240, 360, 480, 720)

        /** The step once past [SEEK_TOTALS]: its last one (4 min). */
        private val SEEK_LAST_STEP = SEEK_TOTALS[SEEK_TOTALS.size - 1] - SEEK_TOTALS[SEEK_TOTALS.size - 2]

        /**
         * The biggest step held (s) for a video [duration] s long: about a 16th of it, in whole
         * minutes, so a long film can be crossed in ~10 s held (as on YouTube); never under
         * [SEEK_LAST_STEP], so an episode seeks as before.
         */
        fun seekMaxStep(duration: Double): Long =
            max(SEEK_LAST_STEP, (duration / 16 / 60).roundToLong() * 60)

        /**
         * The step (s) of a seeking's [n]th seek (1: a single press): [SEEK_TOTALS]' steps, then
         * ×1.5 at each seek up to [seekMaxStep] (4 min for an episode: its last step again).
         */
        fun seekStep(n: Int, duration: Double = 0.0): Long {
            if (n <= 0) return 0
            if (n <= SEEK_TOTALS.size) return SEEK_TOTALS[n - 1] - if (n > 1) SEEK_TOTALS[n - 2] else 0
            val cap = seekMaxStep(duration)
            var step = SEEK_LAST_STEP
            repeat(n - SEEK_TOTALS.size) { step = min(cap, step * 3 / 2) }
            return step
        }

        /** How far (s) a seeking has gone after its [n]th seek. */
        fun seekTotal(n: Int, duration: Double = 0.0): Long = (1..n).sumOf { seekStep(it, duration) }

        /** A step from [from] to [to] (video times) passes [point], not starting on it: it stops there. */
        fun snapsAt(from: Double, to: Double, point: Double): Boolean =
            // Not "from != point": a time counted as seekFrom + offset may miss it by a hair.
            abs(from - point) > 0.01 && point > minOf(from, to) && point < maxOf(from, to)

        /** Quick taps one way: 5 s three times, 10 s three times, 15 s three times, then 30 s each. */
        private val TAP_STEPS = longArrayOf(5, 5, 5, 10, 10, 10, 15, 15, 15, 30)

        /** The step (s) of the [n]th quick tap in a row (1: a single tap, 5 s). */
        fun tapStep(n: Int): Long = TAP_STEPS[(n - 1).coerceIn(0, TAP_STEPS.size - 1)]

        /** Taps closer than this (from one's let go to the next one) are quick, in a row. */
        private const val TAP_GAP_MS = 400L

        /** A press this long or longer is a hold: one right after it the same way goes on with it. */
        private const val SPLIT_HOLD_MS = 500L

        /**
         * An IR remote's hold breaks up for ~45 ms (seen on the TV: 0.73 s + 0.66 s, 46 ms apart;
         * taps there were ~0.15 s long): a press within this goes on with it.
         */
        private const val SPLIT_MS = 150L

        /**
         * Held, a seek at most this often: a remote repeats every ~50 ms, and a mark must stay up
         * long enough to let go at it. A phone taps about as often.
         */
        const val SEEK_EVERY_MS = 350L

        /** Presses the same way closer than this are one seeking (a phone's taps come ~350 ms apart). */
        const val SEEK_GAP_MS = 600L

        /** How long the sum of the seeks stays shown; a seek after that starts a new sum. */
        private const val SEEK_SHOWN_MS = 1500L

        private const val STATUS_MS = 2500L
        private const val HINT_MS = 6000L
    }
}
