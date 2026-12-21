package dev.erokhin.holt.web.i18n

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * The app's languages: standard Android resources (res/values = English, values-de, values-pl),
 * one of them chosen in the app rather than by the TV. [resources] are the chosen language's
 * (Compose state: switching redraws everything, no restart); the UI gets them through
 * `HoltUi`'s localized `LocalContext`, so `stringResource()` just works. None chosen follows the
 * TV's language when the app has it, otherwise English.
 */
class Languages(
    private val context: Context,
    /** The saved choice: a language code, or "" to follow the TV. */
    private val saved: () -> String,
    private val save: (String) -> Unit,
    private val system: () -> Locale = { Locale.getDefault() },
) {
    data class Language(val code: String, val name: String)

    /** Every language the app has; English first, then by name. Each one's name is in itself. */
    val available: List<Language> = CODES
        .map { code -> Language(code, nameOf(code)) }
        .sortedWith(compareBy<Language> { it.code != ENGLISH }.thenBy { it.name.lowercase() })

    /** The language on screen. */
    var code by mutableStateOf(ENGLISH)
        private set

    /** The user's pick: a code, or "" when following the TV. */
    var chosen by mutableStateOf(saved())
        private set

    /** The app's resources in the language on screen, for code outside Compose (toasts, controllers). */
    var resources: Resources by mutableStateOf(localized(context, Locale.ENGLISH).resources)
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
        val sys = system()
        return listOf(sys.toLanguageTag(), sys.language).firstOrNull { it in CODES } ?: ENGLISH
    }

    private fun apply(lang: String) {
        code = lang
        resources = localized(context, locale).resources
        onChange(locale)
    }

    companion object {
        const val ENGLISH = "en"

        /** The languages there are res/values folders for (values = English); a test checks they match. */
        val CODES = listOf(ENGLISH, "de", "pl")

        /** [base] with its texts (and plural rules, dates) in [locale]; the rest of [config] stays. */
        fun localized(base: Context, locale: Locale, config: Configuration = base.resources.configuration): Context =
            base.createConfigurationContext(Configuration(config).apply { setLocale(locale) })

        /** "Deutsch", "Polski": the language's name in itself. */
        fun nameOf(code: String): String {
            val locale = Locale.forLanguageTag(code)
            return locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }
        }

        /** What sites are told (Accept-Language): the language, its plain form, then English. */
        fun webLocales(locale: Locale): Array<String> =
            listOf(locale.toLanguageTag(), locale.language, "en-US", "en").distinct().toTypedArray()
    }
}
