package dev.erokhin.holt.web.state.tests

import dev.erokhin.holt.web.state.LongPress
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LongPressTest {
    private var now = 10_000L
    private val press = LongPress { now }

    /** OK down at [now], held long enough 400 ms later (still down). */
    private fun hold() {
        press.press()
        now += 400
        press.held()
    }

    /** OK let go, and the moment after it that the menu waits. */
    private fun letGo(afterMs: Long = 300) {
        press.up()
        now += afterMs
    }

    @Test
    fun aShortClickOpensNothing() {
        press.press()
        now += 120
        letGo()
        assertFalse(press.released())
        assertFalse(press.forLongPress)
    }

    @Test
    fun letGoTheMenuOpensOnce() {
        hold()
        letGo()
        assertTrue(press.released())
        assertFalse(press.released())
    }

    @Test
    fun theMenuOpensWhileOkIsHeldAndLettingGoDoesNothingMore() {
        hold()
        now += 200
        assertTrue(press.released())
        assertTrue(press.forLongPress)
        letGo()
        assertFalse(press.released())
    }

    @Test
    fun aFieldsAnswerCountsDuringALongHoldAndForAWhileAfterLettingGo() {
        hold()
        now += 200
        press.released()
        now += 4_000
        assertTrue(press.forLongPress)
        letGo(LongPress.WINDOW_MS - 1)
        assertTrue(press.forLongPress)
        now += 1
        assertFalse(press.forLongPress)
    }

    @Test
    fun forgottenBeforeTheMenuOpenedNothingOpens() {
        // Back while OK is held: another page, the long press was for the old one.
        hold()
        press.forget()
        now += 200
        assertFalse(press.released())
    }

    @Test
    fun anotherButtonBeforeTheLongPressOpensNothing() {
        press.press()
        now += 250
        press.cancel()
        now += 150
        press.held()
        now += 200
        assertFalse(press.released())
        assertFalse(press.forLongPress)
        assertFalse(press.contextMenuWelcome)
    }

    @Test
    fun anotherButtonAfterTheLongPressOpensNothing() {
        hold()
        now += 100
        press.cancel()
        now += 100
        assertFalse(press.released())
        assertFalse(press.forLongPress)
        letGo(LongPress.CLOSED_MS)
        // A mouse's right click later is welcome again, and the next press starts afresh.
        assertTrue(press.contextMenuWelcome)
        hold()
        assertTrue(press.forLongPress)
    }

    @Test
    fun anotherButtonWithNoPressGoingCancelsNothing() {
        // Arrows and the like between presses: a mouse's right click stays welcome.
        press.cancel()
        assertTrue(press.contextMenuWelcome)
        hold()
        now += 200
        assertTrue(press.released())
    }

    @Test
    fun heldForLongTheMenuStillOpens() {
        hold()
        now += 5_000
        letGo()
        assertTrue(press.released())
    }

    @Test
    fun thePageAnsweredNoPageMenu() {
        hold()
        press.answered()
        letGo()
        assertFalse(press.released())
    }

    @Test
    fun thePagesAnswerBeforeOurLongPressCounts() {
        // The page's own long press is shorter than ours: its answer comes while OK is down.
        press.press()
        now += 400
        assertTrue(press.forLongPress)
        press.answered()
        now += 50
        press.held()
        letGo()
        assertFalse(press.released())
    }

    @Test
    fun thePagesLateAnswerCountsForAWhileAfterLettingGo() {
        hold()
        now += 5_000
        letGo(0)
        press.released()
        now += LongPress.WINDOW_MS - 1
        assertTrue(press.forLongPress)
        now += 1
        assertFalse(press.forLongPress)
    }

    @Test
    fun aClickAfterTheMenuClosedIsJustAClick() {
        hold()
        letGo()
        press.released()
        now += 400
        press.closed()
        assertFalse(press.forLongPress)
        // The next click (say, into a field) isn't a long press either, once let go.
        press.press()
        now += 100
        letGo()
        assertFalse(press.forLongPress)
        assertFalse(press.released())
    }

    @Test
    fun theNextPressEndsAnUnfinishedLongPress() {
        hold()
        press.press()
        press.up()
        assertFalse(press.forLongPress)
        assertFalse(press.released())
    }

    @Test
    fun aMouseRightClickIsWelcome() {
        // No OK at all: the page's context menu comes by itself.
        assertTrue(press.contextMenuWelcome)
        hold()
        letGo()
        press.released()
        now += 10_000
        assertTrue(press.contextMenuWelcome)
    }

    @Test
    fun aContextMenuRightAfterTheMenuClosedIsALateOne() {
        hold()
        letGo()
        press.answered()
        now += 500
        press.closed()
        now += LongPress.CLOSED_MS - 1
        assertFalse(press.contextMenuWelcome)
        now += 1
        assertTrue(press.contextMenuWelcome)
    }

    @Test
    fun aMenuReplacedByAnotherPanelDoesntDropARightClick() {
        hold()
        letGo()
        press.released()
        // Another panel took the menu's place; a minute later its absence is noticed.
        now += 60_000
        press.forget()
        assertTrue(press.contextMenuWelcome)
        assertFalse(press.forLongPress)
        assertFalse(press.released())
    }

    @Test
    fun aPhonesLongPressTakesTheFieldsAnswerWhileTheFingerStaysDown() {
        // A phone's second tap: its key-up is instant, but the finger stays on the page and is
        // let go (up) only after the long press.
        press.press()
        now += 380
        assertTrue(press.forLongPress)
        press.answered()
        now += 20
        press.held()
        now += 250
        press.up()
        assertFalse(press.released())
    }

    @Test
    fun aNewPressAfterTheMenuClosedIsWelcomeAtOnce() {
        hold()
        letGo()
        press.closed()
        hold()
        assertTrue(press.contextMenuWelcome)
    }
}
