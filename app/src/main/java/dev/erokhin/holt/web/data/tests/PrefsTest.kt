package dev.erokhin.holt.web.data.tests

import androidx.test.core.app.ApplicationProvider
import dev.erokhin.holt.web.data.Prefs
import dev.erokhin.holt.web.data.SearchEngines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PrefsTest {
    private val prefs = Prefs(ApplicationProvider.getApplicationContext())

    @Test
    fun addressesStayAddresses() {
        assertEquals("https://example.com", prefs.toUrl("example.com"))
        assertEquals("https://example.com/a?b=c", prefs.toUrl("  example.com/a?b=c  "))
        assertEquals("http://example.com", prefs.toUrl("http://example.com"))
        assertEquals("about:config", prefs.toUrl("about:config"))
        assertEquals("https://localhost:8080", prefs.toUrl("localhost:8080"))
    }

    @Test
    fun everythingElseIsASearch() {
        assertEquals("https://duckduckgo.com/?q=tv%20browser", prefs.toUrl("tv browser"))
        assertEquals("https://duckduckgo.com/?q=holt", prefs.toUrl("holt"))
        assertEquals("https://duckduckgo.com/?q=end.", prefs.toUrl("end."))
        assertEquals("https://duckduckgo.com/?q=a%26b%3Dc", prefs.toUrl("a&b=c"))
        assertEquals("", prefs.toUrl("   "))
    }

    @Test
    fun theChosenEngineSearches() {
        prefs.engineId = "google"
        assertEquals("https://www.google.com/search?q=tv%20browser", prefs.toUrl("tv browser"))
        assertEquals("Google", prefs.engineName)
    }

    @Test
    fun yourOwnEngine() {
        prefs.engineId = SearchEngines.CUSTOM
        prefs.customTemplate = "https://search.example/?find=%s&lang=de"
        assertEquals("https://search.example/?find=tv%20browser&lang=de", prefs.toUrl("tv browser"))
        // No name of its own: the UI shows "your search engine" in the app's language.
        assertNull(prefs.engineName)
    }

    @Test
    fun yourOwnEngineWithoutPlaceholderFallsBack() {
        prefs.engineId = SearchEngines.CUSTOM
        prefs.customTemplate = "https://search.example/"
        assertEquals("https://duckduckgo.com/?q=holt", prefs.toUrl("holt"))
    }

    @Test
    fun anUnknownEngineFallsBack() {
        prefs.engineId = "gone"
        assertEquals("ddg", prefs.engineId)
        assertEquals("DuckDuckGo", prefs.engineName)
    }

    @Test
    fun screenEdgesDoNothingUntilChosen() {
        assertEquals("", prefs.leftEdge)
        assertEquals("", prefs.rightEdge)
        prefs.leftEdge = "MENU"
        assertEquals("MENU", prefs.leftEdge)
    }
}
