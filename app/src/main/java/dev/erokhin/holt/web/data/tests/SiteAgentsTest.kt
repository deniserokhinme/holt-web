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
    fun aSiteIsItsMainDomain() {
        agents().set("www.example.com", true)
        assertTrue(agents().isChrome("login.example.com"))
        assertTrue(agents().isChrome("example.com"))
        assertFalse(agents().isChrome("example.org"))
        assertEquals("bbc.co.uk", SiteAgents.siteOf("news.bbc.co.uk"))
        assertEquals("site.de", SiteAgents.siteOf("M.Site.DE"))
        assertEquals("192.168.1.5", SiteAgents.siteOf("192.168.1.5"))
        assertEquals("localhost", SiteAgents.siteOf("localhost"))
        assertEquals("me.github.io", SiteAgents.siteOf("www.me.github.io"))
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
        // Chrome 158 was the stable one in December 2026; a year on, 12 more at most (13 come out).
        val dec24 = 1_798_070_400_000L // 2026-12-24
        assertEquals(158, SiteAgents.chromeMajorAt(dec24))
        assertEquals(158, SiteAgents.chromeMajorAt(dec24 - 365L * 86_400_000))
        assertEquals(170, SiteAgents.chromeMajorAt(dec24 + 365L * 86_400_000))
        assertTrue(SiteAgents.chrome(desktop = true, 160).contains("Windows NT 10.0; Win64; x64"))
        assertTrue(SiteAgents.chrome(desktop = true, 160).contains("Chrome/160.0.0.0 Safari/537.36"))
        assertTrue(SiteAgents.chrome(desktop = false, 160).contains("Android 10; K"))
        assertTrue(SiteAgents.chrome(desktop = false, 160).contains("Mobile Safari/537.36"))
    }
}
