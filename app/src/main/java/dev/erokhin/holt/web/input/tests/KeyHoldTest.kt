package dev.erokhin.holt.web.input.tests

import dev.erokhin.holt.web.input.KeyHold
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyHoldTest {
    private val hold = KeyHold(holdMs = 500)

    @Test
    fun repeatsBecomeAHoldOnceAfterHalfASecond() {
        assertFalse(hold.down(7, 0, 1_000))
        assertFalse(hold.down(7, 1, 1_400))
        assertTrue(hold.down(7, 2, 1_500))
        assertFalse(hold.down(7, 3, 1_600))
        assertTrue(hold.held)
    }

    @Test
    fun aShortPressIsNotHeld() {
        hold.down(7, 0, 1_000)
        assertFalse(hold.held)
        assertEquals(7, hold.code)
        hold.clear()
        assertEquals(-1, hold.code)
    }

    @Test
    fun anotherButtonsRepeatsDontCount() {
        hold.down(7, 0, 1_000)
        assertFalse(hold.down(8, 5, 2_000))
    }

    @Test
    fun withoutRepeatsTheReleaseTells() {
        hold.down(7, 0, 1_000)
        assertTrue(hold.up(7, heldMs = 700))
        assertTrue(hold.held)
    }

    @Test
    fun aShortReleaseIsAPress() {
        hold.down(7, 0, 1_000)
        assertFalse(hold.up(7, heldMs = 120))
        assertFalse(hold.held)
    }

    @Test
    fun aHoldFromRepeatsDoesntHappenTwice() {
        hold.down(7, 0, 1_000)
        hold.down(7, 1, 1_500)
        assertFalse(hold.up(7, heldMs = 900))
    }

    @Test
    fun releaseShortHoldOrNothing() {
        hold.down(7, 0, 1_000)
        assertEquals(KeyHold.Release.SHORT, hold.release(7, heldMs = 120))
        hold.down(7, 0, 2_000)
        assertEquals(KeyHold.Release.HOLD, hold.release(7, heldMs = 700))
        hold.down(7, 0, 3_000)
        hold.down(7, 1, 3_500)
        assertEquals(KeyHold.Release.NONE, hold.release(7, heldMs = 900))
        assertEquals(-1, hold.code)
    }

    @Test
    fun twoHeldButtonsTheLaterLetGoFirst() {
        // A held (its hold happens), then B goes down and up, then A goes up.
        hold.down(7, 0, 1_000)
        assertTrue(hold.down(7, 1, 1_500))
        hold.down(8, 0, 1_600)
        assertEquals(KeyHold.Release.SHORT, hold.release(8, heldMs = 100))
        assertEquals(KeyHold.Release.NONE, hold.release(7, heldMs = 900))
    }

    @Test
    fun twoHeldButtonsTheEarlierLetGoFirst() {
        // B overtakes A before A's hold: A's release goes by its own length; B's press stays.
        hold.down(7, 0, 1_000)
        hold.down(8, 0, 1_200)
        assertEquals(KeyHold.Release.HOLD, hold.release(7, heldMs = 800))
        assertEquals(8, hold.code)
        assertEquals(KeyHold.Release.SHORT, hold.release(8, heldMs = 200))
        // A short one overtaken is still short.
        hold.down(7, 0, 5_000)
        hold.down(8, 0, 5_100)
        assertEquals(KeyHold.Release.SHORT, hold.release(7, heldMs = 200))
    }

    @Test
    fun aNewPressStartsOver() {
        hold.down(7, 0, 1_000)
        hold.down(7, 1, 1_600)
        hold.down(7, 0, 3_000)
        assertFalse(hold.held)
    }
}
