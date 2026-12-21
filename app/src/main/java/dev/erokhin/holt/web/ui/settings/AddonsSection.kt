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
    FocusBox(
        onClick = { app.addons.openStore() },
        modifier = Modifier.fillMaxWidth().height(60.dp),
        shape = RoundedCornerShape(12.dp),
        color = C.Accent,
        focusedColor = C.Accent,
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(HoltIcons.Puzzle, null, tint = C.OnAccent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_addons_open_store), color = C.OnAccent, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                Text(stringResource(R.string.settings_addons_open_store_note), color = C.OnAccent.copy(alpha = 0.8f), fontSize = 10.sp)
            }
        }
    }
    PillButton(stringResource(R.string.settings_addons_refresh), onClick = { app.addons.refresh() })

    var slug by remember { mutableStateOf("") }
    Label(stringResource(R.string.settings_addons_by_name))
    TextInput(slug, stringResource(R.string.settings_addons_by_name_hint), { slug = it.trim() }) {
        if (slug.isNotBlank()) app.addons.install(addonUrl(slug))
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.settings_addons_by_name_note), color = C.Muted, fontSize = 10.sp)
        Spacer(Modifier.weight(1f))
        PillButton(stringResource(R.string.settings_addons_install), onClick = { app.addons.install(addonUrl(slug)) }, enabled = slug.isNotBlank())
    }

    Label(stringResource(R.string.settings_addons_installed, app.addons.extensions.size))
    if (app.addons.extensions.isEmpty()) {
        Text(stringResource(R.string.settings_addons_none), color = C.Muted, fontSize = 11.sp)
    }
    app.addons.extensions.forEach { ext -> AddonRow(app, ext) }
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
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(C.Surface).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(meta.name ?: ext.id, color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(meta.version, stringResource(if (meta.enabled) R.string.common_on else R.string.common_off).lowercase(locale)).joinToString(" · "),
                    color = if (meta.enabled) C.Green else C.Muted, fontSize = 10.sp,
                )
            }
        }
        val description = meta.description
        if (!description.isNullOrBlank()) {
            Text(description, color = C.Text2, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
