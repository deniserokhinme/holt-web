package dev.erokhin.holt.web.state.tests

import dev.erokhin.holt.web.state.LongPress
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LongPressTest {
    private var now = 10_000L
    private val press = LongPress { now }

    /** OK down at [now], held long enough 450 ms later. */
    private fun hold() {
        press.press()
        now += 450
        press.held()
    }

    @Test
    fun aShortClickOpensNothing() {
        press.press()
        now += 120
        assertFalse(press.released())
        assertFalse(press.recent)
    }

    @Test
    fun letGoTheMenuOpensOnce() {
        hold()
        now += 300
        assertTrue(press.released())
        assertFalse(press.released())
    }

    @Test
    fun heldForLongTheMenuStillOpens() {
        hold()
        now += 5_000
        assertTrue(press.released())
    }

    @Test
    fun thePageAnsweredNoPageMenu() {
        hold()
        press.answered()
        now += 300
        assertFalse(press.released())
    }

    @Test
    fun thePagesLateAnswerCountsForAWhileAfterLettingGo() {
        hold()
        now += 5_000
        press.released()
        now += LongPress.WINDOW_MS - 1
        assertTrue(press.recent)
        now += 1
        assertFalse(press.recent)
    }

    @Test
    fun aClickAfterTheMenuClosedIsJustAClick() {
        hold()
        now += 300
        press.released()
        now += 400
        press.closed()
        assertFalse(press.recent)
        // The next press (say, into a field) isn't a long press either.
        press.press()
        assertFalse(press.recent)
        assertFalse(press.released())
    }

    @Test
    fun theNextPressEndsAnUnfinishedLongPress() {
        hold()
        press.press()
        assertFalse(press.recent)
        assertFalse(press.released())
    }
}
