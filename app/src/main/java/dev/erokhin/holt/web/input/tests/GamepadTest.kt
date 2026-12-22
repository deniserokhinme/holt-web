package dev.erokhin.holt.web.input.tests

import android.view.KeyEvent
import dev.erokhin.holt.web.input.Axes
import dev.erokhin.holt.web.input.AxisKeys
import dev.erokhin.holt.web.input.Gamepad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GamepadTest {
    @Test fun aIsOkAndBIsBack() {
        assertEquals(KeyEvent.KEYCODE_DPAD_CENTER, Gamepad.remoteKey(KeyEvent.KEYCODE_BUTTON_A))
        assertEquals(KeyEvent.KEYCODE_BACK, Gamepad.remoteKey(KeyEvent.KEYCODE_BUTTON_B))
        assertEquals(null, Gamepad.remoteKey(KeyEvent.KEYCODE_BUTTON_X))
    }

    @Test fun aStickAtRestAsksForNothing() {
        assertEquals(0f, Gamepad.curve(0.1f), 0f)
        assertEquals(0f, Gamepad.curve(-0.14f), 0f)
    }

    @Test fun aStickIsSlowNearTheMiddleAndFullAtTheEdge() {
        val half = Gamepad.curve(0.5f)
        assertTrue(half > 0f && half < 0.25f)
        assertEquals(1f, Gamepad.curve(1f), 1e-6f)
        assertEquals(-1f, Gamepad.curve(-1f), 1e-6f)
    }

    @Test fun centeredIgnoresTheTriggers() {
        assertTrue(Axes(x = 0.05f, lt = 1f).centered)
        assertFalse(Axes(rz = 0.6f).centered)
        assertFalse(Axes(hatY = 1f).centered)
    }

    @Test fun theDpadIsArrowsOnAPage() {
        val keys = AxisKeys()
        assertEquals(listOf(KeyEvent.KEYCODE_DPAD_RIGHT to true), keys.update(Axes(hatX = 1f), dpad = true))
        assertEquals(emptyList<Pair<Int, Boolean>>(), keys.update(Axes(hatX = 1f), dpad = true))
        // Straight from ▶ to ◀: one up, one down.
        assertEquals(
            listOf(KeyEvent.KEYCODE_DPAD_RIGHT to false, KeyEvent.KEYCODE_DPAD_LEFT to true),
            keys.update(Axes(hatX = -1f), dpad = true),
        )
        assertEquals(listOf(KeyEvent.KEYCODE_DPAD_LEFT to false), keys.update(Axes(), dpad = true))
    }

    @Test fun offThePageTheDpadIsLeftToAndroidButLetGo() {
        val keys = AxisKeys()
        assertEquals(emptyList<Pair<Int, Boolean>>(), keys.update(Axes(hatY = 1f), dpad = false))
        keys.update(Axes(hatY = -1f), dpad = true)
        // A menu opened with ▲ still held: it's let go, not left pressed.
        assertEquals(listOf(KeyEvent.KEYCODE_DPAD_UP to false), keys.update(Axes(hatY = -1f), dpad = false))
    }

    @Test fun triggersAreButtonsWithSomeSlack() {
        val keys = AxisKeys()
        assertEquals(emptyList<Pair<Int, Boolean>>(), keys.update(Axes(rt = 0.4f), dpad = false))
        assertEquals(listOf(KeyEvent.KEYCODE_BUTTON_R2 to true), keys.update(Axes(rt = 0.6f), dpad = false))
        // Easing off a little doesn't let go.
        assertEquals(emptyList<Pair<Int, Boolean>>(), keys.update(Axes(rt = 0.4f), dpad = false))
        assertEquals(listOf(KeyEvent.KEYCODE_BUTTON_R2 to false), keys.update(Axes(rt = 0.1f), dpad = false))
    }

    @Test fun triggersSentAsKeysAreNotSentTwice() {
        val keys = AxisKeys()
        assertEquals(emptyList<Pair<Int, Boolean>>(), keys.update(Axes(lt = 1f), dpad = true, triggers = false))
    }
}
