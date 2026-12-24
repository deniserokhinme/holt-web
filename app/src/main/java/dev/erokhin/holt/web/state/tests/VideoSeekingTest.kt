package dev.erokhin.holt.web.state.tests

import android.view.KeyEvent
import dev.erokhin.holt.web.engine.PageHelper
import dev.erokhin.holt.web.state.VideoSeek
import dev.erokhin.holt.web.util.Press
import org.junit.Assert.assertEquals
import org.junit.Test

/** How ◀ ▶ seek a video: the sends to the page, by the clock (the step sizes are VideoSeekTest's). */
class VideoSeekingTest {
    private var clock = 0L

    /** The delayed commit: run by [at]. */
    private val waiting = ArrayList<Pair<Runnable, Long>>()
    private val later = object : VideoSeek.Later {
        override fun post(r: Runnable, ms: Long) {
            waiting += r to clock + ms
        }
        override fun cancel(r: Runnable) {
            waiting.removeAll { it.first === r }
        }
    }

    /** What the video was sent: "seek 5", "seekTo 130", "pause", … */
    private val sent = ArrayList<String>()
    private val seek = VideoSeek(
        media = { action, delta -> sent += if (delta == 0.0) action else "$action ${delta.toLong()}" },
        now = { clock },
        later = later,
    )
    private val previews = ArrayList<String>()

    init {
        seek.onPreview = { text, _ -> previews += text }
    }

    /** The clock goes to [t], running what's due on the way. */
    private fun at(t: Long) {
        while (true) {
            val next = waiting.filter { it.second <= t }.minByOrNull { it.second } ?: break
            waiting.remove(next)
            clock = next.second
            next.first.run()
        }
        clock = t
    }

    private fun down(t: Long, repeat: Int = 0, back: Boolean = false) {
        at(t)
        seek.onKey(Press(if (back) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT, true, repeat, t, 0), back)
    }

    private fun up(t: Long, held: Long, back: Boolean = false) {
        at(t)
        seek.onKey(Press(if (back) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT, false, 0, t, held), back)
    }

    /** The video answers where it is. */
    private fun answer(time: Double, paused: Boolean = false, duration: Double = 3_600.0) =
        seek.onState(PageHelper.MediaState(paused, time, duration))

    @Test
    fun aTapGoes5sFurtherOnceLetGo() {
        down(0)
        up(100, held = 100)
        assertEquals(listOf("state"), sent)
        at(2_000)
        // Where it was never came: by 5 s from where it is.
        assertEquals(listOf("state", "seek 5"), sent)
    }

    @Test
    fun heldItPausesAndGoesToTheMarkLetGo() {
        down(0)
        // Where it was: 100 s, playing; it pauses while the time to go to runs.
        assertEquals(null, answer(100.0))
        assertEquals(listOf("state", "pause"), sent)
        down(350, repeat = 1)
        down(700, repeat = 2)
        down(1_050, repeat = 3)
        up(1_100, held = 1_100)
        at(3_000)
        // 5, 10, 15, 30 s: to 130 s, then it plays on.
        assertEquals(listOf("state", "pause", "seekTo 130", "play"), sent)
        assertEquals("▶▶ +30 s  ·  → 2:10 / 1:00:00", previews.last())
    }

    @Test
    fun anIrRemotesBrokenHoldGoesOn() {
        down(0)
        answer(100.0, paused = true)
        down(350, repeat = 1)
        down(700, repeat = 2)
        // The receiver lets go for ~45 ms in the middle of the hold.
        up(730, held = 730)
        down(776)
        down(1_126, repeat = 1)
        up(1_200, held = 424)
        at(3_000)
        // Held all along: 5, 10, 15, 30 s. (A new press at 776 would have started over: 20, 25 s.)
        assertEquals(listOf("state", "seekTo 130"), sent)
    }

    @Test
    fun aPhonesTapsGoByTheMarksToo() {
        // A phone can't hold: it taps ~300 ms apart, each down and up at once.
        for (i in 0 until 4) {
            down(i * 300L)
            if (i == 0) answer(100.0, paused = true)
            up(i * 300L, held = 0)
        }
        at(3_000)
        assertEquals(listOf("state", "seekTo 130"), sent)
    }

    @Test
    fun quickTapsCorrectByLittle() {
        down(0)
        answer(100.0, paused = true)
        up(100, held = 100)
        down(300)
        up(400, held = 100)
        down(600)
        up(700, held = 100)
        at(3_000)
        // 5 s a tap, not the marks of a hold.
        assertEquals(listOf("state", "seekTo 115"), sent)
    }

    @Test
    fun aSeekingStopsWhereItStoppedLastTime() {
        seek.snapPoint = { 125.0 }
        down(0)
        answer(100.0, paused = true)
        down(350, repeat = 1)
        down(700, repeat = 2)
        // 115 → 130 would pass 125: it stops there; let go, it goes there.
        down(1_050, repeat = 3)
        up(1_100, held = 1_100)
        at(3_000)
        assertEquals(listOf("state", "seekTo 125"), sent)
    }

    @Test
    fun itStaysWithinTheVideo() {
        down(0)
        answer(3_590.0, paused = true)
        down(350, repeat = 1)
        down(700, repeat = 2)
        up(800, held = 800)
        at(3_000)
        assertEquals(listOf("state", "seekTo 3600"), sent)
    }

    @Test
    fun outOfFullScreenASeekingNotLetGoGoesNow() {
        down(0)
        answer(100.0)
        down(350, repeat = 1)
        seek.reset(fullScreen = false)
        assertEquals(listOf("state", "pause", "seekTo 110", "play"), sent)
        at(3_000)
        assertEquals(4, sent.size)
    }

    @Test
    fun intoFullScreenItIsDropped() {
        down(0)
        answer(100.0)
        seek.reset(fullScreen = true)
        at(3_000)
        assertEquals(listOf("state", "pause"), sent)
    }
}
