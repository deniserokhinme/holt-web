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
    fun aNewPressStartsOver() {
        hold.down(7, 0, 1_000)
        hold.down(7, 1, 1_600)
        hold.down(7, 0, 3_000)
        assertFalse(hold.held)
    }
}
