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
import dev.erokhin.holt.web.i18n.texts
import dev.erokhin.holt.web.i18n.with
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*
import org.mozilla.geckoview.WebExtension

@Composable
internal fun AddonsSection(app: HoltApp) {
    val s = texts().settings.addons
    Heading(s.title, s.subtitle)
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
                Text(s.openStore, color = C.OnAccent, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                Text(s.openStoreNote, color = C.OnAccent.copy(alpha = 0.8f), fontSize = 10.sp)
            }
        }
    }
    PillButton(s.refresh, onClick = { app.addons.refresh() })

    var slug by remember { mutableStateOf("") }
    Label(s.byName)
    TextInput(slug, s.byNameHint, { slug = it.trim() }) {
        if (slug.isNotBlank()) app.addons.install(addonUrl(slug))
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(s.byNameNote, color = C.Muted, fontSize = 10.sp)
        Spacer(Modifier.weight(1f))
        PillButton(s.install, onClick = { app.addons.install(addonUrl(slug)) }, enabled = slug.isNotBlank())
    }

    Label(s.installed.with("n" to app.addons.extensions.size))
    if (app.addons.extensions.isEmpty()) {
        Text(s.none, color = C.Muted, fontSize = 11.sp)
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
    val all = texts()
    val s = all.settings.addons
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(C.Surface).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(meta.name ?: ext.id, color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(meta.version, if (meta.enabled) all.common.on.lowercase(all.locale) else all.common.off.lowercase(all.locale)).joinToString(" · "),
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
            PillButton(if (pinned) s.inBar else s.showInBar, onClick = { app.addons.togglePin(ext) }, primary = pinned)
            if (meta.optionsPageUrl != null) PillButton(s.settings, onClick = { app.addons.openOptions(ext) })
            PillButton(if (meta.enabled) s.turnOff else s.turnOn, onClick = { app.addons.setEnabled(ext, !meta.enabled) })
            PillButton(s.update, onClick = { app.addons.update(ext) })
            var confirm by remember { mutableStateOf(false) }
            PillButton(
                if (confirm) s.confirmRemove else s.remove,
                onClick = { if (confirm) app.addons.uninstall(ext) else confirm = true },
                primary = confirm,
            )
        }
    }
}
