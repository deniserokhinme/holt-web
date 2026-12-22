package dev.erokhin.holt.web.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.R

/** Settings → Language. */
@Composable
internal fun LanguageSection(app: HoltApp) {
    Heading(stringResource(R.string.settings_language_title), stringResource(R.string.settings_language_subtitle))
    LanguageChoice(app)
}

/**
 * The app's language: the TV's own, or one the app has resources for (each shown by its own
 * name). Sites get the same language. Used in Settings → Language and the intro's first card.
 */
@Composable
fun LanguageChoice(app: HoltApp) {
    val languages = app.languages
    val choices = listOf("" to stringResource(R.string.settings_language_system)) + languages.available.map { it.code to it.name }
    val chosen = languages.chosen
    choices.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            pair.forEach { (code, name) ->
                OptionRow(name, if (code.isEmpty()) languages.systemName() else null, chosen == code, Modifier.weight(1f)) {
                    languages.choose(code)
                }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}
