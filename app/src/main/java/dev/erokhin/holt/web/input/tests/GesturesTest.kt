package dev.erokhin.holt.web.input.tests

import android.view.KeyEvent
import dev.erokhin.holt.web.data.ControllerKind
import dev.erokhin.holt.web.input.Gesture
import dev.erokhin.holt.web.input.Gestures
import dev.erokhin.holt.web.input.Press
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GesturesTest {
    private val kinds = HashMap<String, ControllerKind>()
    private val gestures = Gestures { kinds[it] }

    private fun send(device: String, code: Int, down: Boolean, time: Long, held: Long = 0) =
        gestures.translate(device, Press(code, down, repeat = 0, time = time, heldMs = held), 100f, 200f)

    /** An OK tap from [time] lasting [held] ms; returns its key-up's gesture. */
    private fun ok(device: String, time: Long, held: Long = 0): Gesture? {
        send(device, KeyEvent.KEYCODE_DPAD_CENTER, down = true, time = time)
        return send(device, KeyEvent.KEYCODE_DPAD_CENTER, down = false, time = time + held, held = held)
    }

    @Test
    fun arrowsAndOk() {
        kinds["r"] = ControllerKind.REMOTE
        assertEquals(Gesture.Arrow(-1, 0, true, 0, 0, false), send("r", KeyEvent.KEYCODE_DPAD_LEFT, true, 0))
        assertEquals(Gesture.Arrow(0, 1, false, 0, 80, false), send("r", KeyEvent.KEYCODE_DPAD_DOWN, false, 80, held = 80))
        assertEquals(Gesture.Ok(true, 0), send("r", KeyEvent.KEYCODE_ENTER, true, 0))
        assertNull(send("r", KeyEvent.KEYCODE_CHANNEL_UP, true, 0))
    }

    @Test
    fun theDeviceSaysWhoseArrowItIs() {
        kinds["p"] = ControllerKind.PHONE
        assertEquals(true, (send("p", KeyEvent.KEYCODE_DPAD_UP, true, 0) as Gesture.Arrow).phone)
        assertEquals(null, (send("new", KeyEvent.KEYCODE_DPAD_UP, true, 0) as Gesture.Arrow).phone)
    }

    @Test
    fun aPhonesTwoTapsAreALongPress() {
        kinds["p"] = ControllerKind.PHONE
        assertEquals(Gesture.Ok(false, 0, longTap = false), ok("p", 1_000))
        assertEquals(Gesture.Ok(false, 0, longTap = true), ok("p", 2_000))
    }

    @Test
    fun aRemoteNeverMakesOne() {
        kinds["r"] = ControllerKind.REMOTE
        ok("r", 1_000)
        assertEquals(Gesture.Ok(false, 0, longTap = false), ok("r", 2_000))
    }

    @Test
    fun theTwoTapsMustComeFromOneDevice() {
        kinds["p"] = ControllerKind.PHONE
        kinds["q"] = ControllerKind.PHONE
        ok("p", 1_000)
        assertEquals(Gesture.Ok(false, 0, longTap = false), ok("q", 2_000))
    }
}
