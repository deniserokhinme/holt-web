package dev.erokhin.holt.web.state.tests

import dev.erokhin.holt.web.state.VideoSeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoSeekTest {
    @Test
    fun aPressSeeks5s() {
        assertEquals(5L, VideoSeek.seekStep(1))
        assertEquals(5L, VideoSeek.seekTotal(1))
    }

    @Test
    fun heldItGoesByRoundMarks() {
        val marks = (1..13).map { VideoSeek.seekTotal(it) }
        assertEquals(listOf(5L, 10, 15, 30, 45, 60, 90, 120, 180, 240, 360, 480, 720), marks)
    }

    @Test
    fun thenItGoesOn4MinAtATime() {
        assertEquals(960L, VideoSeek.seekTotal(14))
        assertEquals(1_200L, VideoSeek.seekTotal(15))
        assertEquals(240L, VideoSeek.seekStep(20))
    }

    @Test
    fun theStepsGrowEvenly() {
        // Never smaller than the one before, never a leap (at most ×3: 5 s → 15 s).
        for (n in 2..20) {
            val a = VideoSeek.seekStep(n - 1)
            val b = VideoSeek.seekStep(n)
            assertTrue("step $n: $a → $b", b >= a && b <= a * 3)
        }
    }

    @Test
    fun anEpisodeSeeksAsBefore() {
        // 45 min: the step stays 4 min.
        assertEquals(240L, VideoSeek.seekMaxStep(2_700.0))
        assertEquals(240L, VideoSeek.seekStep(20, 2_700.0))
        assertEquals(960L, VideoSeek.seekTotal(14, 2_700.0))
    }

    @Test
    fun aLongFilmGrowsOnToCrossItInAbout10s() {
        val film = 3 * 3600.0 + 280 // 3:04:40, as on the TV
        assertEquals(720L, VideoSeek.seekMaxStep(film))
        val steps = (14..17).map { VideoSeek.seekStep(it, film) }
        assertEquals(listOf(360L, 540L, 720L, 720L), steps)
        // Held 10 s (a step every 0.35 s): all of it.
        assertTrue(VideoSeek.seekTotal(29, film) >= film)
    }

    @Test
    fun aStepPastWhereItStoppedStopsThere() {
        // From 10:00, a 4 min step past 12:00 stops at 12:00; the next one goes on from there.
        assertTrue(VideoSeek.snapsAt(600.0, 840.0, 720.0))
        assertTrue(VideoSeek.snapsAt(840.0, 600.0, 720.0))
        assertFalse(VideoSeek.snapsAt(720.0, 960.0, 720.0))
        // Not reaching it, or landing right on it: nothing to stop at.
        assertFalse(VideoSeek.snapsAt(600.0, 700.0, 720.0))
        assertFalse(VideoSeek.snapsAt(600.0, 720.0, 720.0))
        // Stopped there, counted back as start + offset a hair short of it: it goes on past.
        val from = 17.3
        val stoppedAt = from + (2400.7 - from)
        assertFalse(VideoSeek.snapsAt(stoppedAt - 1e-9, stoppedAt + 240, 2400.7))
    }

    @Test
    fun quickTapsGrowGently() {
        val steps = (1..12).map { VideoSeek.tapStep(it) }
        assertEquals(listOf(5L, 5, 5, 10, 10, 10, 15, 15, 15, 30, 30, 30), steps)
        // 17 taps in a row: 5:30, not 1:25.
        assertEquals(330L, (1..17).sumOf { VideoSeek.tapStep(it) })
    }

    @Test
    fun theStepsAddUpToTheMarks() {
        var total = 0L
        for (n in 1..14) {
            total += VideoSeek.seekStep(n)
            assertEquals(VideoSeek.seekTotal(n), total)
        }
    }
}
