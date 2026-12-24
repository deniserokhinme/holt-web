package dev.erokhin.holt.web.state.tests

import dev.erokhin.holt.web.input.Press
import dev.erokhin.holt.web.state.CursorMode
import dev.erokhin.holt.web.state.Mode
import dev.erokhin.holt.web.state.Modes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModesTest {
    private class Fake(id: Mode) : CursorMode(id) {
        override var on = false
        val keys = mutableListOf<Int>()
        var takeKeys = false

        override fun start() { on = true }
        override fun stop() { on = false }
        override fun onKey(press: Press): Boolean {
            keys += press.code
            return takeKeys
        }

        /** A mode may leave by itself (zoom on OK). */
        fun leaveNow() = leave()
    }

    private val parts = Mode.entries.associateWith { Fake(it) }
    private val modes = Modes(parts.values.toList())

    private fun press(code: Int) = Press(code, down = true, repeat = 0, time = 0L, heldMs = 0L)

    @Test fun enteringOneLeavesTheOthers() {
        modes.enter(Mode.SCROLL)
        modes.enter(Mode.ZOOM)
        assertTrue(parts.getValue(Mode.ZOOM).on)
        assertFalse(parts.getValue(Mode.SCROLL).on)
        assertEquals(Mode.ZOOM, modes.current)
    }

    @Test fun enteringTheSameModeKeepsIt() {
        modes.enter(Mode.VIDEO)
        modes.enter(Mode.VIDEO)
        assertEquals(Mode.VIDEO, modes.current)
    }

    @Test fun toggleTurnsItOff() {
        modes.toggle(Mode.SCROLL)
        assertEquals(Mode.SCROLL, modes.current)
        modes.toggle(Mode.SCROLL)
        assertNull(modes.current)
    }

    @Test fun leaveWithNothingOnSaysSo() {
        assertFalse(modes.leave())
        modes.enter(Mode.VIDEO)
        assertTrue(modes.leave())
        assertNull(modes.current)
    }

    @Test fun backReturnsToTheCursor() {
        assertFalse(modes.back())
        modes.enter(Mode.ZOOM)
        assertTrue(modes.back())
        assertNull(modes.current)
    }

    @Test fun aModeCanLeaveByItself() {
        modes.enter(Mode.ZOOM)
        parts.getValue(Mode.ZOOM).leaveNow()
        assertNull(modes.current)
    }

    @Test fun keysGoToTheModeThatsOn() {
        assertFalse(modes.onKey(press(1)))
        modes.enter(Mode.ZOOM)
        parts.getValue(Mode.ZOOM).takeKeys = true
        assertTrue(modes.onKey(press(2)))
        assertEquals(listOf(2), parts.getValue(Mode.ZOOM).keys)
        assertTrue(parts.getValue(Mode.SCROLL).keys.isEmpty())
    }

    @Test fun aKeyTheModeLeavesGoesOn() {
        modes.enter(Mode.SCROLL)
        assertFalse(modes.onKey(press(3)))
    }

    @Test fun currentFollowsPrecedence() {
        // Parts can turn on by themselves (selection starts from a long press).
        parts.getValue(Mode.SCROLL).on = true
        parts.getValue(Mode.SELECT).on = true
        assertEquals(Mode.SELECT, modes.current)
        assertTrue(modes.leave())
        assertEquals(Mode.SCROLL, modes.current)
    }
}
