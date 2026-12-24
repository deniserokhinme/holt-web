package dev.erokhin.holt.web.state

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import dev.erokhin.holt.web.engine.PageHelper
import dev.erokhin.holt.web.util.Press
import dev.erokhin.holt.web.util.Timing
import dev.erokhin.holt.web.util.clockText
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Seeking a video with ◀ ▶ (see [VideoControls]): held, like YouTube's, the time to go to runs on
 * at the top and the video goes there once let go; quick taps correct by a little; a phone's taps
 * and an IR remote's broken-up hold count as holding. Only the time to go to changes while it's
 * held ([onPreview]); the video is sent there once ([commit]).
 *
 * [media] sends the video an action (see PageHelper.media); [now] and [later] are the clock and the
 * delayed commit, so it can be tested without Android.
 */
class VideoSeek(
    private val media: (action: String, delta: Double) -> Unit,
    private val now: () -> Long = SystemClock::uptimeMillis,
    private val later: Later = HandlerLater(),
) {
    /** Runs a task a moment later (Android's main Handler; tests have their own). */
    interface Later {
        fun post(r: Runnable, ms: Long)
        fun cancel(r: Runnable)
    }

    private class HandlerLater : Later {
        private val handler = Handler(Looper.getMainLooper())
        override fun post(r: Runnable, ms: Long) {
            handler.postDelayed(r, ms)
        }
        override fun cancel(r: Runnable) = handler.removeCallbacks(r)
    }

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

    /**
     * The video goes to the time shown a moment after the seeking stops: a phone's taps or a
     * remote's quick ones may go on, and an IR remote's hold may come back (see [onKey]).
     */
    private val commitLater = Runnable { commit() }

    /**
     * A time a seeking stops at on its way, for a step (Continue watching's: where it stopped last
     * time, while it offers to go there); null: none.
     */
    var snapPoint: () -> Double? = { null }

    /** A step of a seeking: the controls' hint goes. */
    var onStep: () -> Unit = {}

    /** What to show at the top while a seeking is held: the time to go to, and the bar. */
    var onPreview: (text: String, bar: SeekBar?) -> Unit = { _, _ -> }

    /** [snapPoint] as the sum began: it stays for the whole seeking, though the offer runs out. */
    private var sumMark = Double.NaN

    /** A seeking sent the video somewhere. */
    var onSeeked: () -> Unit = {}

    /** A video went full screen or back ([fullScreen]): a seeking not let go yet goes now out of it, is dropped into it (maybe another video). */
    fun reset(fullScreen: Boolean) {
        if (!fullScreen) commit() else later.cancel(commitLater)
        duration = 0.0
        summing = false
        pauseWanted = false
        resumeAfter = false
        seekFrom = Double.NaN
        seekOffset = 0.0
        seekSent = 0.0
        seekCount = 0
        tapCount = 0
    }

    /** The next seek starts a new sum (Video controls turned on). */
    fun newSum() {
        summing = false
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
    fun onKey(press: Press, back: Boolean) {
        val now = now()
        if (press.down) {
            if (press.repeat > 0) {
                if (now - lastSeek >= SEEK_EVERY_MS) seekOnce(now, back, Seek.HOLD)
            } else if (back == upBack && upHeld >= SPLIT_HOLD_MS && now - upAt <= SPLIT_MS) {
                // The same hold, broken up by the IR receiver.
                later.cancel(commitLater)
                if (now - lastSeek >= SEEK_EVERY_MS) seekOnce(now, back, Seek.HOLD)
                else later.post(commitLater, SEEK_GAP_MS)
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
        later.cancel(commitLater)
        later.post(commitLater, if (press.heldMs >= SPLIT_HOLD_MS) SPLIT_MS else TAP_GAP_MS)
    }

    /**
     * One step of a seeking (see [onKey] for how far). Only the time to go to changes (shown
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
        if (newSum) commit()
        // A seeking begins: the video stands still while the time to go to runs (see onState).
        if (!goingOn && !resumeAfter) pauseWanted = true
        if (newSum) {
            summing = true
            sumMark = snapPoint() ?: Double.NaN
            seekFrom = Double.NaN
            seekOffset = 0.0
            seekSent = 0.0
            // Where is it now? (Asked before any seek, so the first answer is the time before.)
            media("state", 0.0)
        } else if (pauseWanted) {
            // Is it playing? (A correction after the video went on.)
            media("state", 0.0)
        }
        seekOffset = snap(seekOffset, clampOffset(seekOffset + step * if (back) -1 else 1))
        seekBack = back
        lastSeek = now
        onStep()
        showPreview()
        later.cancel(commitLater)
        later.post(commitLater, SEEK_GAP_MS)
    }

    /**
     * The seeking is let go: the video goes to the time shown. To that very time, once it's known:
     * the video played on while the button was held, so "that much further" would land further.
     */
    fun commit() {
        later.cancel(commitLater)
        pauseWanted = false
        val delta = seekOffset - seekSent
        if (delta != 0.0) {
            seekSent = seekOffset
            if (seekFrom.isNaN()) {
                // Where it was isn't known yet: by that much, from where it is. The sum starts
                // over from there, so an answer coming after this (the time after the seek) isn't
                // gone past by this seek again.
                media("seek", delta)
                seekOffset = 0.0
                seekSent = 0.0
            } else {
                media("seekTo", seekFrom + seekOffset)
            }
            onSeeked()
        }
        // Paused for the seeking: it plays on from there.
        if (resumeAfter) {
            resumeAfter = false
            media("play", 0.0)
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
        onPreview(seekText(seekOffset, seekBack) + to, bar)
    }

    /**
     * The video answered where it is. Returns what to show at the top: the time (and the sum of a
     * seeking just let go); null: a seeking is still held, its preview is up ([onPreview]).
     */
    fun onState(state: PageHelper.MediaState): Pair<String, SeekBar?>? {
        duration = state.duration
        val time = clock(state.time) + if (state.duration > 0) " / ${clock(state.duration)}" else ""
        val seeking = summing && now() - lastSeek < SEEK_SHOWN_MS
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
                media("pause", 0.0)
            }
        }
        // Still held: the time to go to stays up, not the time the video is at.
        if (seeking && seekOffset != seekSent) {
            showPreview()
            return null
        }
        val seek = if (seeking) seekText(state.time - seekFrom, seekBack) else ""
        val bar = if (state.duration > 0) {
            SeekBar(
                state.time, if (seeking) seekFrom else Double.NaN, state.duration, seeking = false, paused = state.paused,
                mark = if (seeking) sumMark else snapPoint() ?: Double.NaN,
            )
        } else null
        return seek + (if (state.paused) "❚❚  " else "▶  ") + time to bar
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
    }
}
