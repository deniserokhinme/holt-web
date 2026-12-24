package dev.erokhin.holt.web.input.tests

import dev.erokhin.holt.web.input.TapStreak
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TapStreakTest {
    /** The streak itself, without the aiming taps before it (see the tests at the end for those). */
    private val axis = TapStreak(singles = 0)

    @Test
    fun firstTapIsNotAStreak() {
        assertFalse(axis.tap(1, 1_000, 1f))
        assertEquals(0f, axis.speed)
    }

    @Test
    fun quickTapsTheSameWayMakeAStreak() {
        axis.tap(1, 1_000, 1f)
        assertTrue(axis.tap(1, 1_300, 1f))
        assertEquals(1, axis.streak)
        // 2nd step of a streak (20 px) every 300 ms.
        assertEquals(20f * 1000f / 300f, axis.speed, 0.01f)
    }

    @Test
    fun aRealRemotesQuickPressesStaySmallSteps() {
        axis.tap(1, 1_000, 1f)
        axis.release(90) // a button pressed for 90 ms, not a phone's instant tap
        assertFalse(axis.tap(1, 1_300, 1f))
        assertEquals(0f, axis.speed)
        axis.release(80)
        assertFalse(axis.tap(1, 1_600, 1f))
        assertFalse(axis.streaking(1, 1_700))
    }

    @Test
    fun phoneTapsStillMakeAStreak() {
        axis.tap(1, 1_000, 1f)
        axis.release(3)
        assertTrue(axis.tap(1, 1_300, 1f))
    }

    @Test
    fun aKnownRemoteNeverStreaksAKnownPhoneAlwaysDoes() {
        val remote = TapStreak(singles = 0)
        remote.tap(1, 1_000, 1f, phone = false)
        remote.release(1) // instant, but it's a remote
        assertFalse(remote.tap(1, 1_300, 1f, phone = false))
        val phone = TapStreak(singles = 0)
        phone.tap(1, 1_000, 1f, phone = true)
        phone.release(200)
        assertTrue(phone.tap(1, 1_300, 1f, phone = true))
    }

    @Test
    fun theSpeedHasTheTapsDirection() {
        axis.tap(-1, 1_000, 1f)
        axis.tap(-1, 1_300, 1f)
        assertTrue(axis.speed < 0f)
    }

    @Test
    fun turningAroundStartsOver() {
        axis.tap(1, 1_000, 1f)
        axis.tap(1, 1_300, 1f)
        assertFalse(axis.tap(-1, 1_600, 1f))
        assertEquals(0f, axis.speed)
        assertEquals(0, axis.streak)
    }

    @Test
    fun aLongPauseEndsTheStreak() {
        axis.tap(1, 1_000, 1f)
        assertFalse(axis.tap(1, 1_000 + TapStreak.STREAK_MS, 1f))
    }

    @Test
    fun streaking() {
        axis.tap(1, 1_000, 1f)
        assertTrue(axis.streaking(1, 1_200))
        assertFalse(axis.streaking(-1, 1_200))
        assertFalse(axis.streaking(1, 1_000 + TapStreak.STREAK_MS))
    }

    @Test
    fun stepsGrowAndThenStay() {
        var t = 1_000L
        axis.tap(1, t, 1f)
        val speeds = (1..12).map {
            t += 300
            axis.tap(1, t, 1f)
            axis.speed
        }
        assertTrue(speeds.zipWithNext().all { (a, b) -> b >= a })
        assertEquals(TapStreak.STREAK_STEPS.last() * 1000f / 300f, speeds.last(), 0.01f)
    }

    @Test
    fun theSpeedSettingScalesTheSteps() {
        val slow = TapStreak(singles = 0).apply { tap(1, 1_000, 0.5f); tap(1, 1_300, 0.5f) }
        val fast = TapStreak(singles = 0).apply { tap(1, 1_000, 2f); tap(1, 1_300, 2f) }
        assertEquals(slow.speed * 4f, fast.speed, 0.01f)
    }

    @Test
    fun veryQuickTapsCountAsTheShortestGap() {
        axis.tap(1, 1_000, 1f)
        axis.tap(1, 1_040, 1f)
        assertEquals(TapStreak.MIN_INTERVAL_MS.toFloat(), axis.interval)
    }

    @Test
    fun theGapIsAveraged() {
        axis.tap(1, 1_000, 1f)
        axis.tap(1, 1_300, 1f) // 300
        axis.tap(1, 1_500, 1f) // 200
        assertEquals(300f * 0.6f + 200f * 0.4f, axis.interval, 0.01f)
    }

    @Test
    fun movesAtFullSpeedUntilTheNextTapIsDue() {
        axis.tap(1, 1_000, 1f)
        axis.tap(1, 1_300, 1f)
        val speed = axis.speed
        assertEquals(speed * 0.016f, axis.advance(1_310, 0.016f), 0.001f)
    }

    @Test
    fun thenEasesOffAndStops() {
        axis.tap(1, 1_000, 1f)
        axis.tap(1, 1_300, 1f)
        val speed = axis.speed
        val late = axis.until + 1
        val step = axis.advance(late, 0.016f)
        assertTrue(step > 0f && step < speed * 0.016f)
        repeat(100) { axis.advance(late, 0.016f) }
        assertEquals(0f, axis.speed)
        assertEquals(0f, axis.advance(late, 0.016f))
    }

    @Test
    fun stop() {
        axis.tap(1, 1_000, 1f)
        axis.tap(1, 1_300, 1f)
        axis.stop()
        assertEquals(0f, axis.speed)
        assertEquals(0, axis.streak)
        assertEquals(0f, axis.advance(1_310, 0.016f))
    }

    // --- Aiming: a phone's first quick taps in a row are single steps ---

    @Test
    fun theFirstFourQuickTapsAreSingleStepsThatGrow() {
        val aim = TapStreak()
        var t = 1_000L
        val scales = (1..TapStreak.SINGLE_TAPS).map {
            assertFalse(aim.tap(1, t, 1f, phone = true))
            assertEquals(0f, aim.speed)
            t += 300
            aim.singleScale
        }
        assertEquals(TapStreak.SINGLE_SCALES.toList(), scales)
        // The fifth glides, at a streak's first step.
        assertTrue(aim.tap(1, t, 1f, phone = true))
        assertEquals(1, aim.streak)
        assertEquals(20f * 1000f / 300f, aim.speed, 0.01f)
    }

    @Test
    fun unevenAimingTapsFromTheTvNeverGlide() {
        // Taps a phone sent on the TCL TV while aiming at a link (ms apart): 416, 253, 248, 251
        // is five in a row, the most seen; the fifth may start a glide, the four before it don't.
        val aim = TapStreak()
        var t = 1_000L
        assertFalse(aim.tap(-1, t, 1f, phone = true))
        for (gap in longArrayOf(416, 253, 248)) {
            t += gap
            assertFalse(aim.tap(-1, t, 1f, phone = true))
        }
        assertEquals(0f, aim.speed)
    }

    @Test
    fun aPauseOrATurnStartsTheSingleStepsOver() {
        val aim = TapStreak()
        repeat(3) { aim.tap(1, 1_000L + it * 300, 1f, phone = true) }
        assertEquals(3, aim.taps)
        aim.tap(-1, 2_000, 1f, phone = true)
        assertEquals(1, aim.taps)
        assertEquals(1f, aim.singleScale)
        aim.tap(-1, 2_000 + TapStreak.STREAK_MS, 1f, phone = true)
        assertEquals(1, aim.taps)
    }
}
