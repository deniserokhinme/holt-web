package dev.erokhin.holt.web.state.tests

import dev.erokhin.holt.web.state.Mode
import dev.erokhin.holt.web.state.Modes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModesTest {
    private class Fake : Modes.Part {
        override var on = false
        override fun start() { on = true }
        override fun stop() { on = false }
    }

    private val parts = Mode.entries.associateWith { Fake() }
    private val modes = Modes(parts)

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

    @Test fun currentFollowsPrecedence() {
        // Parts can turn on by themselves (selection starts from a long press).
        parts.getValue(Mode.SCROLL).on = true
        parts.getValue(Mode.SELECT).on = true
        assertEquals(Mode.SELECT, modes.current)
        assertTrue(modes.leave())
        assertEquals(Mode.SCROLL, modes.current)
    }
}
