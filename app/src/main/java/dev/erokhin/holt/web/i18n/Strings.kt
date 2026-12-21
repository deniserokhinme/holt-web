package dev.erokhin.holt.web.i18n

import android.icu.text.PluralRules
import java.util.Locale
import kotlinx.serialization.Serializable

/** `{name}` placeholders filled in: `"Continue from {time}?".with("time" to "23:41")`. */
fun String.with(vararg args: Pair<String, Any?>): String {
    var out = this
    for ((name, value) in args) out = out.replace("{$name}", value.toString())
    return out
}

/**
 * A text that depends on a number: the language's plural forms (CLDR: Polish has one / few /
 * many, English one / other). `{n}` is the number.
 */
@Serializable
data class Plural(
    val zero: String? = null,
    val one: String? = null,
    val two: String? = null,
    val few: String? = null,
    val many: String? = null,
    val other: String,
) {
    fun count(n: Int, vararg args: Pair<String, Any?>): String {
        val form = runCatching { PluralRules.forLocale(pluralLocale).select(n.toDouble()) }.getOrDefault("other")
        val text = when (form) {
            "zero" -> zero
            "one" -> one
            "two" -> two
            "few" -> few
            "many" -> many
            else -> null
        } ?: other
        return text.with("n" to n, *args)
    }

    internal companion object {
        /** The language on screen, for picking the form (set by [Languages]). */
        @Volatile
        var pluralLocale: Locale = Locale.ENGLISH
    }
}
