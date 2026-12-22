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

    @Test fun aShortPressIsAClick() {
        wheel.down(0L)
        assertFalse(wheel.due(300L))
        assertEquals(Release.Click, wheel.up(300L))
        assertFalse(wheel.holding)
    }

    @Test fun lettingGoWithoutTheRingIsARightClick() {
        wheel.down(0L)
        assertEquals(Release.RightClick, wheel.up(700L))
    }

    @Test fun theRingComesUpOnceAfterTheDelay() {
        wheel.down(0L)
        assertFalse(wheel.due(999L))
        assertTrue(wheel.due(1000L))
        assertTrue(wheel.shown)
        assertFalse(wheel.due(1100L))
    }

    @Test fun lettingGoWithTheRingUpKeepsItUp() {
        wheel.down(0L)
        wheel.due(1000L)
        assertEquals(Release.Open, wheel.up(1500L))
        assertTrue(wheel.shown)
        assertTrue(wheel.open)
        assertFalse(wheel.holding)
    }

    // A TV remote: nothing for the arrows while OK is held, so they come after.
    @Test fun onTheOpenRingAnArrowTurnsAModeOn() {
        val chosen = listOf(0 to -1, 0 to 1, -1 to 0, 1 to 0).map { (dx, dy) ->
            wheel.down(0L)
            wheel.due(1000L)
            wheel.up(1500L)
            wheel.choose(dx, dy).also { wheel.cancel() }
        }
        assertEquals(listOf(Mode.SCROLL, Mode.SELECT, Mode.ZOOM, Mode.VIDEO), chosen)
    }

    @Test fun theChoiceStaysOnTheRingAMomentAndNoOtherFollows() {
        wheel.down(0L)
        wheel.due(1000L)
        wheel.up(1500L)
        assertEquals(Mode.ZOOM, wheel.choose(-1, 0))
        assertTrue(wheel.shown)
        assertEquals(Mode.ZOOM, wheel.focused)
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
        wheel.due(1000L)
        assertNull(wheel.choose(0, -1)) // still held: that's pointing
        assertTrue(wheel.shown)
    }

    @Test fun okOnTheOpenRingWithNothingPointedAtIsARightClick() {
        wheel.down(0L)
        wheel.due(1000L)
        wheel.up(1500L)
        wheel.down(3000L)
        assertEquals(Release.RightClick, wheel.up(3100L))
        assertFalse(wheel.shown)
    }

    @Test fun arrowsPointAtModes() {
        wheel.down(0L)
        wheel.due(1000L)
        val pointed = listOf(0 to -1, 0 to 1, -1 to 0, 1 to 0).map { (dx, dy) ->
            assertTrue(wheel.point(dx, dy))
            wheel.focused
        }
        assertEquals(listOf(Mode.SCROLL, Mode.SELECT, Mode.ZOOM, Mode.VIDEO), pointed)
        assertTrue(wheel.shown) // pointing keeps the ring up
    }

    // A controller or the emulator: an arrow while OK is still held.
    @Test fun lettingGoPicksWhatWasPointedAtLast() {
        wheel.down(0L)
        wheel.due(1000L)
        wheel.point(0, -1)
        wheel.point(-1, 0)
        assertEquals(Release.Picked(Mode.ZOOM), wheel.up(1600L))
        assertNull(wheel.focused)
        assertFalse(wheel.shown)
    }

    @Test fun beforeTheRingArrowsPointAtNothing() {
        wheel.down(0L)
        assertFalse(wheel.point(1, 0))
        assertNull(wheel.focused)
        assertEquals(Release.RightClick, wheel.up(800L))
    }

    @Test fun aNewHoldStartsWithNothingPointedAt() {
        wheel.down(0L)
        wheel.due(1000L)
        wheel.point(0, 1)
        wheel.cancel()
        wheel.down(2000L)
        assertNull(wheel.focused)
    }

    @Test fun turnedOffItLetsGo() {
        wheel.down(0L)
        wheel.due(1000L)
        wheel.delayMs = 0L
        assertFalse(wheel.on)
        assertFalse(wheel.holding)
        assertFalse(wheel.shown)
    }
}
