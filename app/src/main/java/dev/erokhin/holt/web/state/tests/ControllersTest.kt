package dev.erokhin.holt.web.state.tests

import dev.erokhin.holt.web.data.Controller
import dev.erokhin.holt.web.data.ControllerKind
import dev.erokhin.holt.web.data.ControllerList
import dev.erokhin.holt.web.state.Controllers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric for org.json (the list is saved as JSON).
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ControllersTest {
    private val controllers = Controllers(prefs = null)

    private fun press(key: String, heldMs: Long, repeats: Int = 0) {
        controllers.observe(key, "Device $key", down = true, repeat = 0, heldMs = 0)
        repeat(repeats) { controllers.observe(key, "Device $key", down = true, repeat = it + 1, heldMs = 0) }
        controllers.observe(key, "Device $key", down = false, repeat = 0, heldMs = heldMs)
    }

    @Test
    fun askedAfterTheFirstPressIsOver() {
        controllers.observe("r", "Remote", down = true, repeat = 0, heldMs = 0)
        assertNull(controllers.asking)
        controllers.observe("r", "Remote", down = false, repeat = 0, heldMs = 90)
        assertEquals("r", controllers.asking?.key)
    }

    @Test
    fun aNormalPressLooksLikeARemote() {
        press("r", heldMs = 90)
        assertEquals(ControllerKind.REMOTE, controllers.asking?.guess)
    }

    @Test
    fun anInstantTapLooksLikeAPhone() {
        press("p", heldMs = 2)
        assertEquals(ControllerKind.PHONE, controllers.asking?.guess)
    }

    @Test
    fun holdingMakesItARemoteEvenWithInstantPresses() {
        controllers.canAsk = { false }
        press("ir", heldMs = 1)
        assertEquals(ControllerKind.PHONE, controllers.kindOrGuess("ir"))
        press("ir", heldMs = 1, repeats = 3)
        assertEquals(ControllerKind.REMOTE, controllers.kindOrGuess("ir"))
    }

    @Test
    fun theAnswerIsKeptAndNotAskedAgain() {
        press("r", heldMs = 90)
        controllers.answer(ControllerKind.PHONE)
        assertNull(controllers.asking)
        assertEquals(ControllerKind.PHONE, controllers.kindOrGuess("r"))
        press("r", heldMs = 90)
        assertNull(controllers.asking)
    }

    @Test
    fun laterWaitsForTheNextStart() {
        press("r", heldMs = 90)
        controllers.askLater()
        press("r", heldMs = 90)
        assertNull(controllers.asking)
        assertNull(controllers.kindOf("r"))
    }

    @Test
    fun notAskedWhenItIsntTheTime() {
        controllers.canAsk = { false }
        press("r", heldMs = 90)
        assertNull(controllers.asking)
    }

    @Test
    fun forgetAsksAgain() {
        press("r", heldMs = 90)
        controllers.answer(ControllerKind.REMOTE)
        controllers.forget("r")
        press("r", heldMs = 90)
        assertEquals("r", controllers.asking?.key)
    }

    @Test
    fun theListSurvivesSaving() {
        val list = listOf(Controller("a", "TV remote", ControllerKind.REMOTE), Controller("b", "Phone", ControllerKind.PHONE))
        assertEquals(list, ControllerList.decode(ControllerList.encode(list)))
        assertEquals(emptyList<Controller>(), ControllerList.decode("not json"))
    }
}
