package dev.erokhin.holt.web.i18n

import android.content.Context
import android.content.res.AssetManager
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The app's languages: one JSON file each in assets/i18n (`en.json`, `de.json`, …), so adding a
 * language is adding a file. The chosen one is read into [Texts] and kept in [texts] (Compose
 * state: switching redraws everything, no restart). A text missing from a language comes from
 * English. None chosen follows the TV's language when there's a file for it, otherwise English.
 */
class Languages(
    private val assets: AssetManager,
    /** The saved choice: a language code, or "" to follow the TV. */
    private val saved: () -> String,
    private val save: (String) -> Unit,
    private val system: () -> Locale = { Locale.getDefault() },
) {
    constructor(context: Context, saved: () -> String, save: (String) -> Unit) :
        this(context.assets, saved, save)

    data class Language(val code: String, val name: String)

    /** The files read so far (declared first: [texts] reads English right away). */
    private val files = HashMap<String, JsonObject>()

    /** Every language there's a file for; English first, then by name. */
    val available: List<Language> by lazy {
        runCatching { assets.list(DIR)?.toList() }.getOrNull().orEmpty()
            .filter { it.endsWith(".json") }
            .map { it.removeSuffix(".json") }
            .mapNotNull { code -> raw(code)?.let { Language(code, nameOf(it) ?: code) } }
            .sortedWith(compareBy<Language> { it.code != ENGLISH }.thenBy { it.name.lowercase() })
    }

    /** The texts on screen ([start] reads them; en.json is always there). */
    var texts: Texts by mutableStateOf(requireNotNull(load(ENGLISH)) { "assets/i18n/en.json is missing or broken" })
        private set

    /** The language on screen. */
    var code by mutableStateOf(ENGLISH)
        private set

    /** The user's pick: a code, or "" when following the TV. */
    var chosen by mutableStateOf(saved())
        private set

    /** Called after the language changes (the web engine's languages for sites). */
    var onChange: (Locale) -> Unit = {}

    val locale: Locale get() = Locale.forLanguageTag(code)

    fun start() = apply(resolve())

    /** [choice]: a code, or "" to follow the TV. */
    fun choose(choice: String) {
        save(choice)
        chosen = choice
        apply(resolve())
    }

    /** The language that applies now. */
    fun resolve(): String {
        val pick = saved()
        if (pick.isNotEmpty() && available.any { it.code == pick }) return pick
        return systemCode()
    }

    /** The language following the TV gives (its name, for the choice). */
    fun systemName(): String {
        val code = systemCode()
        return available.firstOrNull { it.code == code }?.name ?: code
    }

    private fun systemCode(): String {
        val codes = available.map { it.code }
        val sys = system()
        return listOf(sys.toLanguageTag(), sys.language).firstOrNull { it in codes } ?: ENGLISH
    }

    private fun apply(lang: String) {
        val loaded = load(lang)
        code = if (loaded != null) lang else ENGLISH
        texts = loaded ?: texts
        Plural.pluralLocale = locale
        onChange(locale)
    }

    /** [lang]'s texts over English, so whatever it lacks is English. */
    fun load(lang: String): Texts? = runCatching {
        val english = raw(ENGLISH) ?: return null
        val own = if (lang == ENGLISH) english else raw(lang) ?: return null
        JSON.decodeFromJsonElement(Texts.serializer(), merge(english, own))
    }.onFailure { Log.w(TAG, "can't read $lang", it) }.getOrNull()

    private fun raw(lang: String): JsonObject? = files[lang] ?: runCatching {
        assets.open("$DIR/$lang.json").bufferedReader().use { JSON.parseToJsonElement(it.readText()).jsonObject }
    }.getOrNull()?.also { files[lang] = it }

    companion object {
        const val DIR = "i18n"
        const val ENGLISH = "en"
        private const val TAG = "HoltLanguages"

        private val JSON = Json { ignoreUnknownKeys = true }

        /** What sites are told (Accept-Language): the language, its plain form, then English. */
        fun webLocales(locale: Locale): Array<String> =
            listOf(locale.toLanguageTag(), locale.language, "en-US", "en").distinct().toTypedArray()

        /** [over] on top of [base], object by object: a key [over] lacks keeps [base]'s value. */
        fun merge(base: JsonObject, over: JsonObject): JsonObject = JsonObject(
            base + over.mapValues { (key, value) ->
                val under = base[key]
                if (value is JsonObject && under is JsonObject && !isPlural(value)) merge(under, value) else value
            },
        )

        private fun isPlural(e: JsonElement) = e is JsonObject && "other" in e

        /** `_meta.name`: the language's own name ("Deutsch"). */
        private fun nameOf(file: JsonObject): String? =
            (file["_meta"] as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull
    }
}
