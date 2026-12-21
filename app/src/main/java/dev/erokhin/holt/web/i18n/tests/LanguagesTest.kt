package dev.erokhin.holt.web.i18n.tests

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.data.RemoteAction
import dev.erokhin.holt.web.i18n.Languages
import dev.erokhin.holt.web.i18n.label
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.w3c.dom.Element

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LanguagesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private var saved = ""

    private fun languages(system: Locale = Locale.ENGLISH) =
        Languages(context, { saved }, { saved = it }, { system }).apply { start() }

    private val res = File("src/main/res")

    /** A strings.xml as name → the text (a plural: its forms joined), translatable ones only. */
    private fun strings(dir: String): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(res, "$dir/strings.xml"))
        val root = doc.documentElement
        return (0 until root.childNodes.length).map { root.childNodes.item(it) }.filterIsInstance<Element>()
            .filter { it.getAttribute("translatable") != "false" }
            .associate { it.getAttribute("name") to it.textContent }
    }

    /** The %1$s, %2$d… a text takes. */
    private fun args(text: String) = Regex("""%(\d+)\$""").findAll(text).map { it.groupValues[1] }.toSet()

    @Test
    fun theFoldersAreTheLanguages() {
        val folders = res.listFiles().orEmpty()
            .filter { it.name.startsWith("values") && File(it, "strings.xml").exists() }
            .map { it.name.removePrefix("values").removePrefix("-").ifEmpty { "en" } }
        assertEquals(Languages.CODES.toSet(), folders.toSet())
        val l = languages()
        assertEquals(listOf("en", "de", "pl"), l.available.map { it.code })
        assertEquals(listOf("English", "Deutsch", "Polski"), l.available.map { it.name })
    }

    @Test
    fun everyLanguageHasEveryTextWithTheSameArguments() {
        val english = strings("values")
        for (code in Languages.CODES - "en") {
            val own = strings("values-$code")
            assertEquals("$code lacks", emptySet<String>(), english.keys - own.keys)
            assertEquals("$code has extra", emptySet<String>(), own.keys - english.keys)
            for ((name, text) in own) assertEquals("$code $name", args(english.getValue(name)), args(text))
        }
    }

    @Test
    fun theTvLanguageWhenTheAppHasIt() {
        assertEquals("Einstellungen", languages(Locale.GERMANY).resources.getString(R.string.settings_title))
        assertEquals("Ustawienia", languages(Locale.forLanguageTag("pl-PL")).resources.getString(R.string.settings_title))
        // No French: English.
        val french = languages(Locale.FRANCE)
        assertEquals("en", french.code)
        assertEquals("Settings", french.resources.getString(R.string.settings_title))
    }

    @Test
    fun theChoiceWinsOverTheTv() {
        val l = languages(Locale.GERMANY)
        l.choose("pl")
        assertEquals("pl", saved)
        assertEquals("pl", l.code)
        assertEquals("Ustawienia", l.resources.getString(R.string.settings_title))
        // English over a German TV: the default values, not the TV's values-de.
        l.choose("en")
        assertEquals("Settings", l.resources.getString(R.string.settings_title))
        // Back to following the TV.
        l.choose("")
        assertEquals("de", l.code)
        assertEquals("Deutsch", l.systemName())
    }

    @Test
    fun anUnknownChoiceFollowsTheTv() {
        saved = "xx"
        assertEquals("de", languages(Locale.GERMANY).code)
    }

    @Test
    fun polishPlurals() {
        val l = languages()
        l.choose("pl")
        fun pages(n: Int) = l.resources.getQuantityString(R.plurals.history_pages, n, n)
        assertEquals("1 strona", pages(1))
        assertEquals("2 strony", pages(2))
        assertEquals("5 stron", pages(5))
        assertEquals("22 strony", pages(22))
        assertEquals("12 stron", pages(12))
    }

    @Test
    fun englishPlurals() {
        val r = languages().resources
        assertEquals("1 page", r.getQuantityString(R.plurals.history_pages, 1, 1))
        assertEquals("3 pages", r.getQuantityString(R.plurals.history_pages, 3, 3))
    }

    @Test
    fun placeholders() {
        val r = languages().resources
        assertEquals("Hold Back", r.getString(R.string.keys_hold, r.getString(R.string.keys_back)))
        assertEquals("Search DuckDuckGo for “tv”", r.getString(R.string.address_search_for, "DuckDuckGo", "tv"))
        assertEquals("Zoom 120%", r.getString(R.string.page_zoom, 120))
        // Not formatted: the %s is what the user types into the template.
        assertTrue(r.getString(R.string.settings_search_custom_note).startsWith("%s "))
        // A translation can put the arguments in another order.
        val de = languages(Locale.GERMANY).resources
        assertEquals("„tv“ mit DuckDuckGo suchen", de.getString(R.string.address_search_for, "DuckDuckGo", "tv"))
    }

    @Test
    fun doubleSpacesAreKept() {
        assertTrue(languages().resources.getString(R.string.cursor_continue_from, "1:00").contains("  ·  "))
    }

    @Test
    fun sitesGetTheLanguage() {
        assertEquals(listOf("de-DE", "de", "en-US", "en"), Languages.webLocales(Locale.GERMANY).toList())
        assertEquals(listOf("en", "en-US"), Languages.webLocales(Locale.ENGLISH).toList())
    }

    @Test
    fun everyRemoteActionHasALabel() {
        val r = languages().resources
        for (a in RemoteAction.entries) assertTrue(r.getString(a.label).isNotBlank())
    }
}
