package dev.erokhin.holt.web.input.tests

import dev.erokhin.holt.web.input.OkEcho
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OkEchoTest {
    private val echo = OkEcho()

    /** OK held from [down] to [up]: true if any of it was dropped. */
    private fun press(down: Long, up: Long): Boolean {
        val a = echo.drop(down = true, repeat = 0, downTime = down, eventTime = down)
        val b = echo.drop(down = false, repeat = 0, downTime = down, eventTime = up)
        return a || b
    }

    // Times from a TCL remote's log: a 1.5 s hold, then its own short OK.
    @Test fun theShortOkRightAfterALongOneIsDropped() {
        assertFalse(press(26_208, 27_761))
        assertTrue(press(28_009, 28_155))
    }

    @Test fun onlyThatOne() {
        press(26_208, 27_761)
        press(28_009, 28_155)
        assertFalse(press(28_346, 28_500))
    }

    @Test fun afterAShortOkNothingIsDropped() {
        assertFalse(press(10_000, 10_150))
        assertFalse(press(10_300, 10_400))
    }

    @Test fun aLaterOkIsAPersons() {
        press(26_208, 27_761)
        assertFalse(press(28_200, 28_300))
    }

    @Test fun theEchosRepeatsGoToo() {
        press(0, 1_500)
        assertTrue(echo.drop(down = true, repeat = 0, downTime = 1_700, eventTime = 1_700))
        assertTrue(echo.drop(down = true, repeat = 1, downTime = 1_700, eventTime = 1_750))
        assertTrue(echo.drop(down = false, repeat = 0, downTime = 1_700, eventTime = 1_800))
    }
}
