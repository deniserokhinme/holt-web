package dev.erokhin.holt.web.state.tests

import dev.erokhin.holt.web.state.Layer
import dev.erokhin.holt.web.state.Navigator
import dev.erokhin.holt.web.state.Overlay
import dev.erokhin.holt.web.state.QrRequest
import dev.erokhin.holt.web.state.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NavigatorTest {
    private val nav = Navigator(hasPage = { true }).apply { show(Screen.BROWSER) }

    @Test
    fun aPanelOpenedFromAnotherLiesOnIt() {
        nav.toggle(Overlay.MENU)
        nav.overlay = Overlay.SITE
        assertEquals(listOf(Layer.Panel(Overlay.MENU), Layer.Panel(Overlay.SITE)), nav.stack)
        assertEquals(Overlay.SITE, nav.overlay)
        // Back on the site panel: the menu again.
        nav.close(Overlay.SITE)
        assertEquals(Layer.Panel(Overlay.MENU), nav.top)
    }

    @Test
    fun donePanelsGoAllAtOnceWithTheBar() {
        nav.enterTopBar(fullScreen = false)
        nav.overlay = Overlay.MENU
        nav.overlay = Overlay.SITE
        nav.overlay = Overlay.NONE
        assertNull(nav.top)
    }

    @Test
    fun aPanelFromTheBarGoesBackToIt() {
        nav.enterTopBar(fullScreen = false)
        assertEquals(true, nav.barFocus)
        nav.overlay = Overlay.SITE
        // Under the panel the bar keeps its button, but has no keys.
        assertEquals(false, nav.barFocus)
        assertEquals(true, nav.barOpen)
        nav.close(Overlay.SITE)
        assertEquals(true, nav.barFocus)
    }

    @Test
    fun theTopPanelTogglesOff() {
        nav.toggle(Overlay.MENU)
        nav.toggle(Overlay.MENU)
        assertNull(nav.top)
    }

    @Test
    fun aPanelIsOnceInTheStack() {
        nav.toggle(Overlay.MENU)
        nav.toggle(Overlay.QUICK)
        nav.toggle(Overlay.MENU)
        assertEquals(listOf(Layer.Panel(Overlay.QUICK), Layer.Panel(Overlay.MENU)), nav.stack)
    }

    @Test
    fun theCursorHasKeysOnlyOverThePageOrAPopup() {
        assertEquals(true, nav.pageHasKeys)
        nav.overlay = Overlay.POPUP
        assertEquals(true, nav.pageHasKeys)
        nav.showQr("https://example.com")
        assertEquals(false, nav.pageHasKeys)
        nav.qr = null
        nav.enterTopBar(fullScreen = false)
        assertEquals(false, nav.pageHasKeys)
    }

    @Test
    fun dialogsFromElsewhereGoOnTop() {
        nav.toggle(Overlay.MENU)
        nav.shown(Layer.Stall, true)
        nav.shown(Layer.Stall, true)
        assertEquals(listOf(Layer.Panel(Overlay.MENU), Layer.Stall), nav.stack)
        assertEquals(true, nav.dialog)
        nav.shown(Layer.Stall, false)
        assertEquals(Layer.Panel(Overlay.MENU), nav.top)
    }

    @Test
    fun aPanelOpenedUnderADialogStaysUnderIt() {
        nav.showQr("a")
        nav.toggle(Overlay.MENU)
        assertEquals(Layer.Qr(QrRequest("a")), nav.top)
        nav.qr = null
        assertEquals(Layer.Panel(Overlay.MENU), nav.top)
    }

    @Test
    fun aNewQrReplacesTheOld() {
        nav.showQr("a")
        nav.showQr("b")
        assertEquals(listOf(Layer.Qr(QrRequest("b"))), nav.stack)
    }

    @Test
    fun anotherScreenTakesThePanelsButNotTheDialogs() {
        nav.enterTopBar(fullScreen = false)
        nav.overlay = Overlay.MENU
        nav.openLink = "https://example.com"
        nav.show(Screen.HOME)
        assertEquals(listOf<Layer>(Layer.OpenLink("https://example.com")), nav.stack)
    }
}
