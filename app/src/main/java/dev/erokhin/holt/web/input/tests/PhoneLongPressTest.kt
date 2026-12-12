package dev.erokhin.holt.web.input.tests

import dev.erokhin.holt.web.input.PhoneLongPress
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneLongPressTest {
    private val press = PhoneLongPress()

    /** An OK press from [time] lasting [held] ms; true if it completed a phone long press. */
    private fun ok(time: Long, held: Long = 0, x: Float = 100f, y: Float = 200f): Boolean {
        press.down(time, x, y)
        return press.up(time + held, x, y)
    }

    @Test
    fun twoInstantTapsASecondApartAreALongPress() {
        assertFalse(ok(1_000))
        assertTrue(ok(2_000))
    }

    @Test
    fun ordinaryClicksAreNot() {
        assertFalse(ok(1_000, held = 80))
        assertFalse(ok(2_000, held = 80))
    }

    @Test
    fun aHeldPressInBetweenBreaksThePair() {
        assertFalse(ok(1_000))
        assertFalse(ok(2_000, held = 80))
        assertFalse(ok(3_000))
    }

    @Test
    fun tooCloseOrTooFarApartIsNot() {
        assertFalse(ok(1_000))
        assertFalse(ok(1_500)) // a double click
        assertFalse(ok(3_500)) // two separate clicks (1.5 s after the last one)
    }

    @Test
    fun theEdgesOfTheGapCount() {
        assertFalse(ok(1_000))
        assertTrue(ok(1_000 + PhoneLongPress.GAP_MS.first))
        assertFalse(ok(10_000))
        assertTrue(ok(10_000 + PhoneLongPress.GAP_MS.last))
    }

    @Test
    fun theCursorMustNotHaveMoved() {
        assertFalse(ok(1_000, x = 100f))
        assertFalse(ok(2_000, x = 140f))
    }

    @Test
    fun aLongPressDoesNotStartTheNextOne() {
        assertFalse(ok(1_000))
        assertTrue(ok(2_000))
        assertFalse(ok(3_000))
        assertTrue(ok(4_000))
    }
}
