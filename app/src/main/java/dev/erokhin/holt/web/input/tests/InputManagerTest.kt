package dev.erokhin.holt.web.input.tests

import android.view.KeyEvent
import dev.erokhin.holt.web.data.ControllerKind
import dev.erokhin.holt.web.input.Drift
import dev.erokhin.holt.web.input.GamepadRemote
import dev.erokhin.holt.web.input.Gesture
import dev.erokhin.holt.web.input.InputManager
import dev.erokhin.holt.web.input.PhoneRemote
import dev.erokhin.holt.web.input.Press
import dev.erokhin.holt.web.input.Remote
import dev.erokhin.holt.web.input.TapStreak
import dev.erokhin.holt.web.input.TvRemote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class InputManagerTest {
    private val kinds = HashMap<String, ControllerKind>()
    private val input = InputManager { kinds[it] }

    private fun send(device: String, code: Int, down: Boolean, time: Long, held: Long = 0) =
        input.of(device).translate(Press(code, down, repeat = 0, time = time, heldMs = held), 100f, 200f)

    /** An OK tap from [time] lasting [held] ms; returns its key-up's gesture. */
    private fun ok(device: String, time: Long, held: Long = 0): Gesture? {
        send(device, KeyEvent.KEYCODE_DPAD_CENTER, down = true, time = time)
        return send(device, KeyEvent.KEYCODE_DPAD_CENTER, down = false, time = time + held, held = held)
    }

    @Test
    fun arrowsAndOk() {
        assertEquals(Gesture.Arrow(-1, 0, true, 0, 0), send("r", KeyEvent.KEYCODE_DPAD_LEFT, true, 0))
        assertEquals(Gesture.Arrow(0, 1, false, 0, 80), send("r", KeyEvent.KEYCODE_DPAD_DOWN, false, 80, held = 80))
        assertEquals(Gesture.Ok(true, 0), send("r", KeyEvent.KEYCODE_ENTER, true, 0))
        assertNull(send("r", KeyEvent.KEYCODE_CHANNEL_UP, true, 0))
    }

    @Test
    fun devicesAreMadeAsTheyCome() {
        assertEquals(0, input.all.size)
        input.of("a")
        input.of("b")
        input.of("a")
        assertEquals(2, input.all.size)
    }

    @Test
    fun aNewDeviceIsARemoteUntilItIsKnown() {
        val first = input.of("x")
        assertTrue(first is TvRemote)
        kinds["x"] = ControllerKind.PHONE
        val phone = input.of("x")
        assertTrue(phone is PhoneRemote)
        // Its held buttons go over to the new object.
        assertSame(first.hold, phone.hold)
        assertSame(phone, input.of("x"))
        assertEquals(1, input.all.size)
    }

    @Test
    fun aControllerStaysOne() {
        assertTrue(input.gamepad("g") is GamepadRemote)
        assertEquals(Remote.Kind.GAMEPAD, input.of("g").kind)
    }

    @Test
    fun aPhonesTwoTapsAreALongPress() {
        kinds["p"] = ControllerKind.PHONE
        assertEquals(Gesture.Ok(false, 0, longTap = false), ok("p", 1_000))
        assertEquals(Gesture.Ok(false, 0, longTap = true), ok("p", 2_000))
    }

    @Test
    fun aRemoteNeverMakesOne() {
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

    @Test
    fun eachDeviceKeepsItsOwnStreak() {
        kinds["p"] = ControllerKind.PHONE
        val phone = input.of("p")
        val remote = input.of("r")
        // A phone's quick taps to the right make a streak (after its single aiming steps)…
        var t = 0L
        repeat(TapStreak.SINGLE_TAPS) {
            assertEquals(false, phone.tap(1, 0, t, 1f))
            t += 300
        }
        assertEquals(true, phone.tap(1, 0, t, 1f))
        // …which the remote's own press in between doesn't break, nor take part in.
        assertEquals(false, remote.tap(1, 0, t + 50, 1f))
        assertEquals(true, phone.tap(1, 0, t + 300, 1f))
        assertEquals(true, phone.gliding)
        assertEquals(false, remote.gliding)
        phone.stopStreaks()
        assertEquals(false, phone.gliding)
    }

    @Test
    fun aStickMovesTheCursorUntilLetGo() {
        val pad = input.gamepad("g") as GamepadRemote
        pad.stick(Gesture.Stick(1f, 0f, scroll = false))
        pad.stick(Gesture.Stick(0f, -0.5f, scroll = true))
        val d = Drift()
        pad.advance(0L, 0.1f, 1f, d)
        assertEquals(GamepadRemote.STICK_SPEED * 0.1f, d.x, 0.01f)
        assertEquals(-GamepadRemote.STICK_SPEED * 0.05f, d.scrollY, 0.01f)
        assertTrue(pad.moving)
        pad.stop()
        assertEquals(false, pad.moving)
    }

    @Test
    fun twoControllersHaveTheirOwnSticks() {
        val a = input.gamepad("a") as GamepadRemote
        val b = input.gamepad("b") as GamepadRemote
        a.stick(Gesture.Stick(1f, 0f, scroll = false))
        assertEquals(true, a.moving)
        assertEquals(false, b.moving)
    }
}
