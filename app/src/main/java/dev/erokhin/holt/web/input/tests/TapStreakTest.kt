package dev.erokhin.holt.web.input.tests

import dev.erokhin.holt.web.input.TapStreak
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TapStreakTest {
    private val axis = TapStreak()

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
        val remote = TapStreak()
        remote.tap(1, 1_000, 1f, phone = false)
        remote.release(1) // instant, but it's a remote
        assertFalse(remote.tap(1, 1_300, 1f, phone = false))
        val phone = TapStreak()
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
        val slow = TapStreak().apply { tap(1, 1_000, 0.5f); tap(1, 1_300, 0.5f) }
        val fast = TapStreak().apply { tap(1, 1_000, 2f); tap(1, 1_300, 2f) }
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
}
