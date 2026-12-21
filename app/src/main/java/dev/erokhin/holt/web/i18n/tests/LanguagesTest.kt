package dev.erokhin.holt.web.i18n.tests

import android.content.res.AssetManager
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import dev.erokhin.holt.web.i18n.Languages
import dev.erokhin.holt.web.i18n.with
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LanguagesTest {
    private val assets: AssetManager = ApplicationProvider.getApplicationContext<Context>().assets
    private var saved = ""

    private fun languages(system: Locale = Locale.ENGLISH) =
        Languages(assets, { saved }, { saved = it }, { system }).apply { start() }

    private fun json(code: String): JsonObject =
        Json.parseToJsonElement(assets.open("i18n/$code.json").bufferedReader().readText()).jsonObject

    /** Every key path in [o]: "settings.cursor.size", … (plurals count as one). */
    private fun keys(o: JsonObject, prefix: String = ""): Set<String> = o.flatMap { (k, v) ->
        val path = prefix + k
        if (v is JsonObject && "other" !in v) keys(v, "$path.") else listOf(path)
    }.toSet()

    @Test
    fun theFilesAreTheLanguages() {
        val l = languages()
        assertEquals(listOf("en", "de", "pl"), l.available.map { it.code })
        assertEquals(listOf("English", "Deutsch", "Polski"), l.available.map { it.name })
    }

    @Test
    fun everyLanguageReadsIntoTexts() {
        val l = languages()
        for (lang in l.available) {
            val texts = requireNotNull(l.load(lang.code)) { "${lang.code} doesn't read" }
            assertEquals(lang.code, texts.meta.code)
        }
    }

    @Test
    fun everyLanguageHasEveryText() {
        val english = keys(json("en"))
        for (code in listOf("de", "pl")) {
            val own = keys(json(code))
            assertEquals("$code lacks", emptySet<String>(), english - own)
            assertEquals("$code has extra", emptySet<String>(), own - english)
        }
    }

    @Test
    fun theTvLanguageWhenThereIsAFile() {
        assertEquals("Einstellungen", languages(Locale.GERMANY).texts.settings.title)
        assertEquals("Ustawienia", languages(Locale.forLanguageTag("pl-PL")).texts.settings.title)
        // No file for French: English.
        assertEquals("Settings", languages(Locale.FRANCE).texts.settings.title)
    }

    @Test
    fun theChoiceWinsOverTheTv() {
        val l = languages(Locale.GERMANY)
        l.choose("pl")
        assertEquals("pl", saved)
        assertEquals("pl", l.code)
        assertEquals("Ustawienia", l.texts.settings.title)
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
        val pages = l.texts.history.pages
        assertEquals("1 strona", pages.count(1))
        assertEquals("2 strony", pages.count(2))
        assertEquals("5 stron", pages.count(5))
        assertEquals("22 strony", pages.count(22))
        assertEquals("12 stron", pages.count(12))
    }

    @Test
    fun englishPlurals() {
        val pages = languages().texts.history.pages
        assertEquals("1 page", pages.count(1))
        assertEquals("3 pages", pages.count(3))
    }

    @Test
    fun aMissingTextComesFromEnglish() {
        val en = json("en")
        val de = JsonObject(json("de") - "common")
        val merged = Languages.merge(en, de)
        assertEquals(en["common"], merged["common"])
        // Kept where the language has it, down to nested objects.
        assertEquals(json("de")["settings"].string("title"), merged["settings"].string("title"))
    }

    @Test
    fun placeholders() {
        val s = languages().texts
        assertEquals("Hold Back", s.keys.hold.with("key" to s.keys.back))
        assertEquals("Search DuckDuckGo for “tv”", s.address.searchFor.with("engine" to "DuckDuckGo", "query" to "tv"))
    }

    @Test
    fun sitesGetTheLanguage() {
        assertEquals(listOf("de-DE", "de", "en-US", "en"), Languages.webLocales(Locale.GERMANY).toList())
        assertEquals(listOf("en", "en-US"), Languages.webLocales(Locale.ENGLISH).toList())
    }

    @Test
    fun everyRemoteActionHasALabel() {
        val s = languages().texts
        for (a in dev.erokhin.holt.web.data.RemoteAction.entries) assertTrue(s.remoteActions.label(a).isNotBlank())
    }

    private fun JsonElement?.string(key: String) = (this as JsonObject)[key]
}
