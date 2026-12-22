package dev.erokhin.holt.web.data.tests

import android.view.KeyEvent
import androidx.test.core.app.ApplicationProvider
import dev.erokhin.holt.web.data.KeyMap
import dev.erokhin.holt.web.data.KeyMap.Binding
import dev.erokhin.holt.web.data.Prefs
import dev.erokhin.holt.web.data.RemoteAction
import dev.erokhin.holt.web.i18n.Languages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class KeyMapTest {
    private val prefs = Prefs(ApplicationProvider.getApplicationContext())
    private val map = KeyMap(prefs)

    @Test
    fun defaults() {
        assertEquals(KeyMap.DEFAULTS, map.bindings)
        assertEquals(RemoteAction.MENU, map.actionFor(KeyEvent.KEYCODE_MENU, hold = false))
        assertEquals(RemoteAction.MENU, map.actionFor(KeyEvent.KEYCODE_BACK, hold = true))
        assertNull(map.actionFor(KeyEvent.KEYCODE_BACK, hold = false))
        assertEquals(RemoteAction.PAGE_DOWN, map.actionFor(KeyEvent.KEYCODE_CHANNEL_DOWN, hold = false))
    }

    @Test
    fun holdingWaitsOnlyForKeysWithAHoldAction() {
        assertTrue(map.hasHold(KeyEvent.KEYCODE_BACK))
        assertFalse(map.hasHold(KeyEvent.KEYCODE_MENU))
    }

    @Test
    fun anAssignmentIsKept() {
        map.assign(Binding(KeyEvent.KEYCODE_PROG_RED, hold = true), RemoteAction.HOME)
        val again = KeyMap(prefs)
        assertEquals(RemoteAction.HOME, again.actionFor(KeyEvent.KEYCODE_PROG_RED, hold = true))
        assertEquals(RemoteAction.RELOAD, again.actionFor(KeyEvent.KEYCODE_PROG_RED, hold = false))
        assertTrue(again.hasHold(KeyEvent.KEYCODE_PROG_RED))
    }

    @Test
    fun assigningAgainReplaces() {
        map.assign(Binding(KeyEvent.KEYCODE_PROG_RED, hold = false), RemoteAction.TABS)
        assertEquals(RemoteAction.TABS, KeyMap(prefs).actionFor(KeyEvent.KEYCODE_PROG_RED, hold = false))
    }

    @Test
    fun clearingAnActionRemovesAllItsButtons() {
        map.clear(RemoteAction.MENU)
        val again = KeyMap(prefs)
        assertTrue(again.keysFor(RemoteAction.MENU).isEmpty())
        assertFalse(again.hasHold(KeyEvent.KEYCODE_BACK))
        assertEquals(RemoteAction.TABS, again.actionFor(KeyEvent.KEYCODE_PROG_BLUE, hold = false))
    }

    @Test
    fun reset() {
        map.clear(RemoteAction.MENU)
        map.reset()
        assertEquals(KeyMap.DEFAULTS, KeyMap(prefs).bindings)
    }

    @Test
    fun brokenSavedEntriesAreSkipped() {
        prefs.keyBindings = "garbage;82=MENU;h4=NOT_AN_ACTION;x=HOME;h183=LIKE;pad"
        val loaded = KeyMap(prefs).bindings
        assertEquals(
            mapOf(Binding(82, false) to RemoteAction.MENU, Binding(183, true) to RemoteAction.LIKE),
            loaded,
        )
    }

    @Test
    fun bindingsSavedBeforeControllersGetTheirDefaultsWhereFree() {
        prefs.keyBindings = "82=MENU;${KeyEvent.KEYCODE_BUTTON_Y}=RELOAD"
        val loaded = KeyMap(prefs)
        assertEquals(RemoteAction.RELOAD, loaded.actionFor(KeyEvent.KEYCODE_BUTTON_Y, hold = false))
        assertEquals(RemoteAction.MENU, loaded.actionFor(KeyEvent.KEYCODE_BUTTON_START, hold = false))
        assertEquals(RemoteAction.ZOOM_IN, loaded.actionFor(KeyEvent.KEYCODE_BUTTON_R2, hold = false))
    }

    @Test
    fun controllerDefaultsComeOnlyOnce() {
        prefs.keyBindings = "82=MENU"
        KeyMap(prefs).clear(RemoteAction.ZOOM_IN)
        assertNull(KeyMap(prefs).actionFor(KeyEvent.KEYCODE_BUTTON_R2, hold = false))
    }

    @Test
    fun aHeldBindingKeepsAControllerButtonTaken() {
        prefs.keyBindings = "h${KeyEvent.KEYCODE_BUTTON_X}=HISTORY"
        assertNull(KeyMap(prefs).actionFor(KeyEvent.KEYCODE_BUTTON_X, hold = false))
    }

    @Test
    fun shortPressesComeFirst() {
        val menu = map.keysFor(RemoteAction.MENU)
        assertFalse(menu.first().hold)
        assertTrue(menu.last().hold)
    }

    @Test
    fun reservedButtons() {
        assertTrue(KeyMap.reserved(KeyEvent.KEYCODE_DPAD_LEFT, hold = false))
        assertTrue(KeyMap.reserved(KeyEvent.KEYCODE_DPAD_CENTER, hold = true))
        assertTrue(KeyMap.reserved(KeyEvent.KEYCODE_HOME, hold = false))
        assertTrue(KeyMap.reserved(KeyEvent.KEYCODE_BACK, hold = false))
        assertFalse(KeyMap.reserved(KeyEvent.KEYCODE_BACK, hold = true))
        assertFalse(KeyMap.reserved(KeyEvent.KEYCODE_MENU, hold = false))
    }

    @Test
    fun buttonNames() {
        val keys = Languages(ApplicationProvider.getApplicationContext(), { "en" }, {}).apply { start() }.resources
        assertEquals("Channel +", KeyMap.keyName(KeyEvent.KEYCODE_CHANNEL_UP, keys))
        assertEquals("5", KeyMap.keyName(KeyEvent.KEYCODE_5, keys))
        assertEquals("Hold Back", Binding(KeyEvent.KEYCODE_BACK, hold = true).label(keys))
        // Other buttons get the system's name for them, which Robolectric doesn't have.
    }

    @Test
    fun aBindingIsWrittenAsCodeWithHoldMark() {
        assertEquals("h4", Binding(4, hold = true).encode())
        assertEquals("82", Binding(82, hold = false).encode())
    }
}
