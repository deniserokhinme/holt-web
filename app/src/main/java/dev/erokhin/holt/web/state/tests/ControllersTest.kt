package dev.erokhin.holt.web.state.tests

import dev.erokhin.holt.web.data.Controller
import dev.erokhin.holt.web.data.ControllerKind
import dev.erokhin.holt.web.data.ControllerList
import dev.erokhin.holt.web.state.Controllers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric for org.json (the list is saved as JSON).
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ControllersTest {
    private val controllers = Controllers(prefs = null)

    private fun press(key: String, heldMs: Long, repeats: Int = 0, phoneService: Boolean = false, software: Boolean = false) {
        fun send(down: Boolean, repeat: Int, held: Long) =
            controllers.observe(key, "Device $key", down, repeat, held, phoneService, software)
        send(down = true, repeat = 0, held = 0)
        repeat(repeats) { send(down = true, repeat = it + 1, held = 0) }
        send(down = false, repeat = 0, held = heldMs)
    }

    @Test
    fun theGooglePhoneServiceIsAPhoneWithoutAsking() {
        controllers.observe("p", "virtual-remote", down = true, repeat = 0, heldMs = 0, phoneService = true)
        assertEquals(ControllerKind.PHONE, controllers.kindOf("p"))
        press("p", heldMs = 2, phoneService = true)
        assertNull(controllers.asking)
    }

    @Test
    fun aRealButtonIsARemoteWithoutAsking() {
        press("r", heldMs = 90)
        assertNull(controllers.asking)
        assertEquals(ControllerKind.REMOTE, controllers.kindOf("r"))
    }

    @Test
    fun aRealButtonHeldIsARemote() {
        press("r", heldMs = 600, repeats = 5)
        assertEquals(ControllerKind.REMOTE, controllers.kindOf("r"))
    }

    @Test
    fun theSignatures() {
        assertTrue(Controllers.isPhoneService(0x18d1, 0x0100, "virtual-remote"))
        assertTrue(Controllers.isPhoneService(0, 0, "virtual-remote"))
        // The TCL remote over Bluetooth.
        assertFalse(Controllers.isPhoneService(0x0417, 0x0304, "BT_RC833A_B5 Consumer Control"))
    }

    @Test
    fun softwareKeysAreAskedAfterTheFirstPress() {
        controllers.observe("v", "Virtual", down = true, repeat = 0, heldMs = 0, software = true)
        assertNull(controllers.asking)
        controllers.observe("v", "Virtual", down = false, repeat = 0, heldMs = 90, software = true)
        assertEquals("v", controllers.asking?.key)
        assertEquals(ControllerKind.REMOTE, controllers.asking?.guess)
    }

    @Test
    fun anInstantTapIsAskedAboutAndLooksLikeAPhone() {
        press("p", heldMs = 2)
        assertEquals(ControllerKind.PHONE, controllers.asking?.guess)
    }

    @Test
    fun aRealPressAfterAnInstantTapSettlesTheQuestion() {
        press("ir", heldMs = 1)
        assertEquals("ir", controllers.asking?.key)
        press("ir", heldMs = 90)
        assertNull(controllers.asking)
        assertEquals(ControllerKind.REMOTE, controllers.kindOf("ir"))
    }

    @Test
    fun theAnswerIsKeptAndNotAskedAgain() {
        press("p", heldMs = 2)
        controllers.answer(ControllerKind.PHONE)
        assertNull(controllers.asking)
        assertEquals(ControllerKind.PHONE, controllers.kindOrGuess("p"))
        press("p", heldMs = 90)
        assertNull(controllers.asking)
        assertEquals(ControllerKind.PHONE, controllers.kindOf("p"))
    }

    @Test
    fun laterWaitsForTheNextStart() {
        press("p", heldMs = 2)
        controllers.askLater()
        press("p", heldMs = 2)
        assertNull(controllers.asking)
        assertNull(controllers.kindOf("p"))
    }

    @Test
    fun notAskedWhenItIsntTheTime() {
        controllers.canAsk = { false }
        press("p", heldMs = 2)
        assertNull(controllers.asking)
        assertEquals(ControllerKind.PHONE, controllers.kindOrGuess("p"))
    }

    @Test
    fun forgetLooksAgain() {
        press("p", heldMs = 2)
        controllers.answer(ControllerKind.REMOTE)
        controllers.forget("p")
        press("p", heldMs = 2)
        assertEquals("p", controllers.asking?.key)
    }

    @Test
    fun theListSurvivesSaving() {
        val list = listOf(Controller("a", "TV remote", ControllerKind.REMOTE), Controller("b", "Phone", ControllerKind.PHONE))
        assertEquals(list, ControllerList.decode(ControllerList.encode(list)))
        assertEquals(emptyList<Controller>(), ControllerList.decode("not json"))
    }
}
