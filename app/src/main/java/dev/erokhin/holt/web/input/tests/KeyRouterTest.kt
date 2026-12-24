package dev.erokhin.holt.web.input.tests

import android.view.KeyEvent
import dev.erokhin.holt.web.data.RemoteAction
import dev.erokhin.holt.web.input.InputManager
import dev.erokhin.holt.web.input.KeyRouter
import dev.erokhin.holt.web.input.Remote
import dev.erokhin.holt.web.state.CursorSource
import dev.erokhin.holt.web.state.Gesture
import dev.erokhin.holt.web.util.Press
import org.junit.Assert.assertEquals
import org.junit.Test

class KeyRouterTest {
    /** The app as the router sees it: what it was asked to do is written down. */
    private class Host : KeyRouter.Host {
        override var capturing = false
        val assigned = mutableListOf<Pair<Int, Boolean>>()
        val taken = mutableListOf<Int>()
        override fun assign(code: Int, hold: Boolean) {
            assigned += code to hold
        }
        override fun takenBySystem(code: Int) {
            taken += code
        }
        override fun stopCapturing() {
            capturing = false
        }

        /** Button → action, pressed (false) or held (true). */
        val bindings = HashMap<Pair<Int, Boolean>, RemoteAction>()
        override fun actionFor(code: Int, hold: Boolean) = bindings[code to hold]
        override fun hasHold(code: Int) = bindings.keys.any { it.first == code && it.second }
        val performed = mutableListOf<RemoteAction>()
        var onPerform: (RemoteAction) -> Unit = {}
        override fun perform(action: RemoteAction, repeat: Boolean) {
            performed += action
            onPerform(action)
        }

        override var asking = false
        override fun observe(press: Press, from: Remote) {}
        var menusCancelled = 0
        override fun cancelPendingMenu() {
            menusCancelled++
        }
        var backs = 0
        var nothingToClose = false
        var exited = false
        override fun back(): Boolean {
            backs++
            return !nothingToClose
        }
        override fun exit() {
            exited = true
        }

        override var typing = false
        override var dialog = false
        override var pageHasKeys = true
        var pageTakes: (Press) -> Boolean = { false }
        override fun pageKey(press: Press) = pageTakes(press)

        override val cursorX = 0f
        override val cursorY = 0f
        val gestures = mutableListOf<Pair<Gesture, CursorSource>>()
        override fun onGesture(g: Gesture, from: CursorSource) {
            gestures += g to from
        }
    }

    private val host = Host()
    private var clock = 0L
    private val router = KeyRouter(host) { clock }
    private val input = InputManager { null }
    private val remote = input.of("remote")
    private val other = input.of("other")

    private fun down(code: Int, repeat: Int = 0, at: Long = 0, from: Remote = remote) =
        router.onKey(Press(code, down = true, repeat = repeat, time = at, heldMs = 0), from)

    private fun up(code: Int, held: Long = 80, at: Long = 0, from: Remote = remote, canceled: Boolean = false) =
        router.onKey(Press(code, down = false, repeat = 0, time = at, heldMs = held, canceled = canceled), from)

    // --- Order ---

    @Test
    fun backGoesToTheAppWhenLetGo() {
        assertEquals(true, down(KeyEvent.KEYCODE_BACK))
        assertEquals(0, host.backs)
        assertEquals(true, up(KeyEvent.KEYCODE_BACK))
        assertEquals(1, host.backs)
        assertEquals(false, host.exited)
    }

    @Test
    fun backWithNothingToCloseLeaves() {
        host.nothingToClose = true
        down(KeyEvent.KEYCODE_BACK)
        up(KeyEvent.KEYCODE_BACK)
        assertEquals(true, host.exited)
    }

    @Test
    fun theCursorGetsArrowsOnThePage() {
        assertEquals(true, down(KeyEvent.KEYCODE_DPAD_LEFT))
        assertEquals(Gesture.Arrow(-1, 0, true, 0, 0), host.gestures.single().first)
        assertEquals(remote, host.gestures.single().second)
    }

    @Test
    fun theModeThatsOnComesBeforeTheCursor() {
        host.pageTakes = { it.code == KeyEvent.KEYCODE_DPAD_CENTER }
        assertEquals(true, down(KeyEvent.KEYCODE_DPAD_CENTER))
        assertEquals(0, host.gestures.size)
        down(KeyEvent.KEYCODE_DPAD_UP)
        assertEquals(1, host.gestures.size)
    }

    @Test
    fun offThePageTheUiGetsTheKeys() {
        host.pageHasKeys = false
        assertEquals(false, down(KeyEvent.KEYCODE_DPAD_DOWN))
        assertEquals(0, host.gestures.size)
    }

    @Test
    fun anAssignedButtonComesBeforeTheCursor() {
        host.bindings[KeyEvent.KEYCODE_DPAD_UP to false] = RemoteAction.TOP_BAR
        down(KeyEvent.KEYCODE_DPAD_UP)
        assertEquals(listOf(RemoteAction.TOP_BAR), host.performed)
        assertEquals(0, host.gestures.size)
    }

    @Test
    fun theDeviceQuestionTakesTheButtonsButBack() {
        host.asking = true
        assertEquals(false, down(KeyEvent.KEYCODE_DPAD_CENTER))
        assertEquals(0, host.gestures.size)
        down(KeyEvent.KEYCODE_BACK)
        up(KeyEvent.KEYCODE_BACK)
        assertEquals(1, host.backs)
    }

    @Test
    fun anotherButtonCancelsTheLongPressMenuButArrowsDont() {
        down(KeyEvent.KEYCODE_DPAD_LEFT)
        assertEquals(0, host.menusCancelled)
        down(KeyEvent.KEYCODE_BACK)
        assertEquals(1, host.menusCancelled)
    }

    // --- Assigned buttons ---

    @Test
    fun aPressedActionFiresOnce() {
        host.bindings[KeyEvent.KEYCODE_PROG_RED to false] = RemoteAction.MENU
        down(KeyEvent.KEYCODE_PROG_RED)
        down(KeyEvent.KEYCODE_PROG_RED, repeat = 1)
        up(KeyEvent.KEYCODE_PROG_RED)
        assertEquals(listOf(RemoteAction.MENU), host.performed)
    }

    @Test
    fun pageDownRepeatsWhileHeld() {
        host.bindings[KeyEvent.KEYCODE_CHANNEL_DOWN to false] = RemoteAction.PAGE_DOWN
        down(KeyEvent.KEYCODE_CHANNEL_DOWN)
        down(KeyEvent.KEYCODE_CHANNEL_DOWN, repeat = 1)
        down(KeyEvent.KEYCODE_CHANNEL_DOWN, repeat = 2)
        assertEquals(3, host.performed.size)
    }

    @Test
    fun aButtonWithAHoldTellsShortFromHeld() {
        host.bindings[KeyEvent.KEYCODE_PROG_RED to false] = RemoteAction.MENU
        host.bindings[KeyEvent.KEYCODE_PROG_RED to true] = RemoteAction.TABS
        // Short: the pressed action, on the key-up.
        down(KeyEvent.KEYCODE_PROG_RED, at = 0)
        assertEquals(0, host.performed.size)
        up(KeyEvent.KEYCODE_PROG_RED, held = 100, at = 100)
        assertEquals(listOf(RemoteAction.MENU), host.performed)
        // Held: the hold action once, as soon as it's a hold; nothing on the key-up.
        down(KeyEvent.KEYCODE_PROG_RED, at = 1_000)
        down(KeyEvent.KEYCODE_PROG_RED, repeat = 1, at = 1_300)
        down(KeyEvent.KEYCODE_PROG_RED, repeat = 2, at = 1_600)
        down(KeyEvent.KEYCODE_PROG_RED, repeat = 3, at = 1_700)
        up(KeyEvent.KEYCODE_PROG_RED, held = 800, at = 1_800)
        assertEquals(listOf(RemoteAction.MENU, RemoteAction.TABS), host.performed)
    }

    @Test
    fun whileTypingDigitsStayDigits() {
        host.bindings[KeyEvent.KEYCODE_1 to false] = RemoteAction.HOME
        host.typing = true
        host.pageHasKeys = false
        assertEquals(false, down(KeyEvent.KEYCODE_1))
        assertEquals(0, host.performed.size)
    }

    @Test
    fun aDialogKeepsTheRemoteInside() {
        host.bindings[KeyEvent.KEYCODE_PROG_RED to false] = RemoteAction.MENU
        host.dialog = true
        host.pageHasKeys = false
        assertEquals(false, down(KeyEvent.KEYCODE_PROG_RED))
        assertEquals(0, host.performed.size)
    }

    // --- A press belongs to whoever took its key-down ---

    @Test
    fun aButtonThatOpensTheAddressBarKeepsItsKeyUp() {
        host.bindings[KeyEvent.KEYCODE_PROG_RED to false] = RemoteAction.ADDRESS
        host.onPerform = {
            host.typing = true
            host.pageHasKeys = false
        }
        assertEquals(true, down(KeyEvent.KEYCODE_PROG_RED))
        // Its key-up doesn't land in the field.
        assertEquals(true, up(KeyEvent.KEYCODE_PROG_RED))
        assertEquals(1, host.performed.size)
    }

    @Test
    fun aPressTheUiTookStaysTheUis() {
        host.pageHasKeys = false
        assertEquals(false, down(KeyEvent.KEYCODE_DPAD_CENTER))
        // The menu closed meanwhile: the key-up still goes to the UI, not to the page.
        host.pageHasKeys = true
        assertEquals(false, up(KeyEvent.KEYCODE_DPAD_CENTER))
        assertEquals(0, host.gestures.size)
    }

    @Test
    fun okHeldOnThePageEndsThereThoughAMenuOpened() {
        down(KeyEvent.KEYCODE_DPAD_CENTER)
        // The long-press menu opened.
        host.pageHasKeys = false
        assertEquals(true, down(KeyEvent.KEYCODE_DPAD_CENTER, repeat = 1))
        assertEquals(true, up(KeyEvent.KEYCODE_DPAD_CENTER, held = 600))
        assertEquals(Gesture.Ok(false, 0), host.gestures.last().first)
    }

    @Test
    fun theSameButtonOnTwoRemotesIsTwoPresses() {
        assertEquals(true, down(KeyEvent.KEYCODE_DPAD_CENTER, from = remote))
        host.pageHasKeys = false
        assertEquals(false, down(KeyEvent.KEYCODE_DPAD_CENTER, from = other))
        // Each key-up goes where its own key-down went.
        assertEquals(false, up(KeyEvent.KEYCODE_DPAD_CENTER, from = other))
        assertEquals(true, up(KeyEvent.KEYCODE_DPAD_CENTER, from = remote))
        assertEquals(listOf<CursorSource>(remote, remote), host.gestures.map { it.second })
    }

    // --- Settings → Remote buttons: assigning ---

    @Test
    fun theNextButtonPressedIsAssigned() {
        host.capturing = true
        assertEquals(true, down(KeyEvent.KEYCODE_PROG_RED))
        assertEquals(true, up(KeyEvent.KEYCODE_PROG_RED, held = 100))
        assertEquals(listOf(KeyEvent.KEYCODE_PROG_RED to false), host.assigned)
        assertEquals(0, host.gestures.size)
    }

    @Test
    fun aButtonHeldIsAssignedToHoldingAndTheRestIsSwallowed() {
        host.capturing = true
        down(KeyEvent.KEYCODE_PROG_RED, at = 0)
        down(KeyEvent.KEYCODE_PROG_RED, repeat = 1, at = 600)
        assertEquals(listOf(KeyEvent.KEYCODE_PROG_RED to true), host.assigned)
        host.capturing = false
        assertEquals(true, down(KeyEvent.KEYCODE_PROG_RED, repeat = 2, at = 700))
        assertEquals(true, up(KeyEvent.KEYCODE_PROG_RED, held = 800, at = 800))
        assertEquals(1, host.assigned.size)
        assertEquals(0, host.performed.size + host.gestures.size)
    }

    @Test
    fun backStopsAssigning() {
        host.capturing = true
        down(KeyEvent.KEYCODE_BACK)
        up(KeyEvent.KEYCODE_BACK, held = 100)
        assertEquals(false, host.capturing)
        assertEquals(0, host.assigned.size)
        assertEquals(0, host.backs)
    }

    @Test
    fun aButtonTheTvOpensSomethingForIsTheTvs() {
        host.capturing = true
        clock = 1_000
        down(KeyEvent.KEYCODE_TV_INPUT)
        clock = 1_300
        router.onWindowFocus(false)
        assertEquals(listOf(KeyEvent.KEYCODE_TV_INPUT), host.taken)
        // Its key-up, cut off by the TV, is no news.
        up(KeyEvent.KEYCODE_TV_INPUT, canceled = true)
        assertEquals(1, host.taken.size)
    }

    @Test
    fun losingTheFocusLaterSaysNothingAboutTheButton() {
        host.capturing = true
        clock = 1_000
        down(KeyEvent.KEYCODE_PROG_RED)
        clock = 3_000
        router.onWindowFocus(false)
        assertEquals(0, host.taken.size)
    }
}
