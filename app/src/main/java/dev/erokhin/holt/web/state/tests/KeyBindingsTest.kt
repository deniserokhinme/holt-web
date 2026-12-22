package dev.erokhin.holt.web.state.tests

import android.content.Context
import android.view.KeyEvent
import androidx.test.core.app.ApplicationProvider
import dev.erokhin.holt.web.data.Prefs
import dev.erokhin.holt.web.data.RemoteAction
import dev.erokhin.holt.web.state.KeyBindings
import dev.erokhin.holt.web.state.Toaster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class KeyBindingsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val keys = KeyBindings(Prefs(context), Toaster { context.resources })

    @Test
    fun aButtonTheTvTakesIsUndoneAndAskedAgain() {
        keys.capturing = RemoteAction.ZOOM_MODE
        keys.assign(KeyEvent.KEYCODE_PROG_RED, hold = false)
        assertEquals(RemoteAction.ZOOM_MODE, keys.map.actionFor(KeyEvent.KEYCODE_PROG_RED, hold = false))

        keys.takenBySystem(KeyEvent.KEYCODE_PROG_RED)
        // Red was Reload before; it is again, and the next press is awaited.
        assertEquals(RemoteAction.RELOAD, keys.map.actionFor(KeyEvent.KEYCODE_PROG_RED, hold = false))
        assertEquals(RemoteAction.ZOOM_MODE, keys.capturing)
    }

    @Test
    fun aButtonTakenBeforeItArrivedKeepsWaiting() {
        keys.capturing = RemoteAction.ZOOM_MODE
        keys.takenBySystem(KeyEvent.KEYCODE_TV_INPUT)
        assertEquals(RemoteAction.ZOOM_MODE, keys.capturing)
        assertNull(keys.map.actionFor(KeyEvent.KEYCODE_TV_INPUT, hold = false))
    }

    @Test
    fun anotherButtonDoesntUndoTheAssignment() {
        keys.capturing = RemoteAction.ZOOM_MODE
        keys.assign(KeyEvent.KEYCODE_PROG_RED, hold = false)
        keys.takenBySystem(KeyEvent.KEYCODE_TV_INPUT)
        assertEquals(RemoteAction.ZOOM_MODE, keys.map.actionFor(KeyEvent.KEYCODE_PROG_RED, hold = false))
    }

    @Test
    fun anOlderAssignmentIsntUndoneByTheNextWait() {
        keys.capturing = RemoteAction.ZOOM_MODE
        keys.assign(KeyEvent.KEYCODE_PROG_RED, hold = false)
        // Assigning the next action: the TV takes Red this time, before it reaches us.
        keys.capturing = RemoteAction.SCROLL_MODE
        keys.takenBySystem(KeyEvent.KEYCODE_PROG_RED)
        assertEquals(RemoteAction.ZOOM_MODE, keys.map.actionFor(KeyEvent.KEYCODE_PROG_RED, hold = false))
        assertEquals(RemoteAction.SCROLL_MODE, keys.capturing)
    }

    @Test
    fun clearingSettlesTheLastAssignment() {
        keys.capturing = RemoteAction.ZOOM_MODE
        keys.assign(KeyEvent.KEYCODE_PROG_RED, hold = false)
        keys.clear(RemoteAction.SCROLL_MODE)
        keys.takenBySystem(KeyEvent.KEYCODE_PROG_RED)
        assertEquals(RemoteAction.ZOOM_MODE, keys.map.actionFor(KeyEvent.KEYCODE_PROG_RED, hold = false))
        assertNull(keys.capturing)
    }
}
