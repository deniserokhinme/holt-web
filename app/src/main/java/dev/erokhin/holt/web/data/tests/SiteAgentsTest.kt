package dev.erokhin.holt.web.data.tests

import dev.erokhin.holt.web.data.SiteAgents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteAgentsTest {
    private var saved = ""
    private fun agents() = SiteAgents(saved, save = { saved = it })

    @Test
    fun aSiteKeepsChromeAcrossRestarts() {
        agents().set("example.com", true)
        assertTrue(agents().isChrome("example.com"))
        assertFalse(agents().isChrome("other.com"))
    }

    @Test
    fun backToFirefoxForgetsIt() {
        val a = agents()
        a.set("example.com", true)
        a.set("example.com", false)
        assertFalse(agents().isChrome("example.com"))
        assertEquals("", saved)
    }

    @Test
    fun anIncognitoChoiceIsNotSaved() {
        val a = agents()
        a.set("secret.com", true, incognito = true)
        assertTrue(a.isChrome("secret.com", incognito = true))
        assertFalse(a.isChrome("secret.com"))
        assertEquals("", saved)
    }

    @Test
    fun clearingTheHistoryClearsIt() {
        val a = agents()
        a.set("example.com", true)
        a.clear()
        assertFalse(agents().isChrome("example.com"))
    }

    @Test
    fun theOldestGoWhenThereAreTooMany() {
        val a = agents()
        repeat(SiteAgents.MAX_SITES + 1) { a.set("site$it.com", true) }
        assertFalse(a.isChrome("site0.com"))
        assertTrue(a.isChrome("site${SiteAgents.MAX_SITES}.com"))
    }

    @Test
    fun chromeOfTheSameAgeAsTheEngine() {
        assertEquals(160, SiteAgents.chromeMajorFor(162))
        assertTrue(SiteAgents.chrome(desktop = true, 160).contains("Windows NT 10.0; Win64; x64"))
        assertTrue(SiteAgents.chrome(desktop = true, 160).contains("Chrome/160.0.0.0 Safari/537.36"))
        assertTrue(SiteAgents.chrome(desktop = false, 160).contains("Android 10; K"))
        assertTrue(SiteAgents.chrome(desktop = false, 160).contains("Mobile Safari/537.36"))
    }
}
