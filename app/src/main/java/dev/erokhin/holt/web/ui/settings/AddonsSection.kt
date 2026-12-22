package dev.erokhin.holt.web.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.i18n.appLocale
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*
import org.mozilla.geckoview.WebExtension

@Composable
internal fun AddonsSection(app: HoltApp) {
    Heading(stringResource(R.string.settings_addons_title), stringResource(R.string.settings_addons_subtitle))
    // A card like the others, not an accent one.
    AccentBox(
        onClick = { app.addons.openStore() },
        modifier = Modifier.fillMaxWidth().height(64.dp),
        shape = RoundedCornerShape(12.dp),
        color = TileColor,
        focusScale = 1.02f,
    ) { lit ->
        Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(HoltIcons.Puzzle, null, tint = if (lit) C.OnAccent else C.Text, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.settings_addons_open_store), color = if (lit) C.OnAccent else C.Text, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Text(stringResource(R.string.settings_addons_open_store_note), color = if (lit) C.OnAccent else C.Text2, fontSize = 13.sp)
            }
        }
    }
    PillButton(stringResource(R.string.settings_addons_refresh), onClick = { app.addons.refresh() }, large = true)

    var slug by remember { mutableStateOf("") }
    Label(stringResource(R.string.settings_addons_by_name))
    // Like the custom search engine: the field, its note right under it, then the button.
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextInput(slug, stringResource(R.string.settings_addons_by_name_hint), { slug = it.trim() }) {
            if (slug.isNotBlank()) app.addons.install(addonUrl(slug))
        }
        Note(stringResource(R.string.settings_addons_by_name_note), C.Text2)
    }
    PillButton(stringResource(R.string.settings_addons_install), onClick = { app.addons.install(addonUrl(slug)) }, enabled = slug.isNotBlank(), large = true)

    Label(stringResource(R.string.settings_addons_installed, app.addons.extensions.size))
    if (app.addons.extensions.isEmpty()) {
        Note(stringResource(R.string.settings_addons_none))
    }
    // Keyed: a row's "press again to remove" stays with its add-on, not with its place in the list.
    app.addons.extensions.forEach { ext -> androidx.compose.runtime.key(ext.id) { AddonRow(app, ext) } }
}

private fun addonUrl(slug: String): String {
    val name = slug.trim().trimEnd('/').substringAfterLast("/addon/").substringBefore('/')
    return "https://addons.mozilla.org/firefox/downloads/latest/$name/latest.xpi"
}

@Composable
private fun AddonRow(app: HoltApp, ext: WebExtension) {
    val meta = ext.metaData
    val locale = appLocale()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TileColor).padding(horizontal = 17.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(meta.name ?: ext.id, color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(meta.version, stringResource(if (meta.enabled) R.string.common_on else R.string.common_off).lowercase(locale)).joinToString(" · "),
                    color = if (meta.enabled) C.Green else C.Muted, fontSize = 12.sp,
                )
            }
        }
        val description = meta.description
        if (!description.isNullOrBlank()) {
            Text(description, color = C.Text2, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp)
        }
        // Up to five buttons in a row: the small size keeps them on one line.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val pinned = ext.id in app.addons.pinned
            PillButton(stringResource(if (pinned) R.string.settings_addons_in_bar else R.string.settings_addons_show_in_bar), onClick = { app.addons.togglePin(ext) }, primary = pinned)
            if (meta.optionsPageUrl != null) PillButton(stringResource(R.string.settings_addons_settings), onClick = { app.addons.openOptions(ext) })
            PillButton(stringResource(if (meta.enabled) R.string.settings_addons_turn_off else R.string.settings_addons_turn_on), onClick = { app.addons.setEnabled(ext, !meta.enabled) })
            PillButton(stringResource(R.string.settings_addons_update), onClick = { app.addons.update(ext) })
            var confirm by remember { mutableStateOf(false) }
            PillButton(
                stringResource(if (confirm) R.string.settings_addons_confirm_remove else R.string.settings_addons_remove),
                onClick = { if (confirm) app.addons.uninstall(ext) else confirm = true },
                primary = confirm,
            )
        }
    }
}
