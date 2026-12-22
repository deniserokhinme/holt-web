package dev.erokhin.holt.web.input.tests

import dev.erokhin.holt.web.input.ModeWheel
import dev.erokhin.holt.web.input.ModeWheel.Release
import dev.erokhin.holt.web.state.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModeWheelTest {
    private val wheel = ModeWheel(delayMs = 1000L)

    /** Hold OK until the ring is up, then let go: the ring stays open. */
    private fun openRing() {
        wheel.down(0L)
        wheel.due(1000L)
        wheel.up(1500L)
    }

    @Test fun aShortPressIsAClick() {
        wheel.down(0L)
        assertFalse(wheel.due(300L))
        assertEquals(Release.CLICK, wheel.up(300L))
        assertFalse(wheel.holding)
    }

    @Test fun lettingGoWithoutTheRingIsARightClick() {
        wheel.down(0L)
        assertEquals(Release.RIGHT_CLICK, wheel.up(700L))
        assertFalse(wheel.shown)
    }

    @Test fun theRingComesUpOnceAfterTheDelay() {
        wheel.down(0L)
        assertFalse(wheel.due(999L))
        assertTrue(wheel.due(1000L))
        assertTrue(wheel.shown)
        assertTrue(wheel.holding)
        assertFalse(wheel.open)
        assertFalse(wheel.due(1100L))
    }

    @Test fun lettingGoWithTheRingUpKeepsItOpen() {
        wheel.down(0L)
        wheel.due(1000L)
        assertEquals(Release.OPEN, wheel.up(1500L))
        assertTrue(wheel.shown)
        assertTrue(wheel.open)
        assertFalse(wheel.holding)
    }

    @Test fun onTheOpenRingAnArrowChoosesAMode() {
        val chosen = listOf(0 to -1, 0 to 1, -1 to 0, 1 to 0).map { (dx, dy) ->
            openRing()
            wheel.choose(dx, dy).also { wheel.cancel() }
        }
        assertEquals(listOf(Mode.SCROLL, Mode.SELECT, Mode.ZOOM, Mode.VIDEO), chosen)
    }

    @Test fun theChoiceStaysOnTheRingAMomentAndNoOtherFollows() {
        openRing()
        assertEquals(Mode.ZOOM, wheel.choose(-1, 0))
        assertTrue(wheel.shown)
        assertEquals(Mode.ZOOM, wheel.chosen)
        assertFalse(wheel.open)
        assertNull(wheel.choose(0, 1))
        wheel.cancel()
        assertNull(wheel.chosen)
        assertFalse(wheel.shown)
    }

    @Test fun withOkHeldOrNoRingArrowsChooseNothing() {
        assertNull(wheel.choose(0, -1))
        wheel.down(0L)
        assertNull(wheel.choose(0, -1)) // held, no ring yet
        wheel.due(1000L)
        assertNull(wheel.choose(0, -1)) // ring up, OK still held
        assertTrue(wheel.shown)
        assertNull(wheel.chosen)
    }

    @Test fun okOnTheOpenRingIsARightClick() {
        openRing()
        wheel.down(3000L)
        assertTrue(wheel.holding)
        assertTrue(wheel.shown)
        assertEquals(Release.RIGHT_CLICK, wheel.up(3100L))
        assertFalse(wheel.shown)
    }

    @Test fun turnedOffItLetsGo() {
        openRing()
        wheel.delayMs = 0L
        assertFalse(wheel.on)
        assertFalse(wheel.holding)
        assertFalse(wheel.shown)
    }
}
