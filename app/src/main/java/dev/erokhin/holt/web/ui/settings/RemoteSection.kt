package dev.erokhin.holt.web.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.i18n.texts
import dev.erokhin.holt.web.data.RemoteAction
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*

@Composable
internal fun RemoteSection(app: HoltApp) {
    val all = texts()
    val s = all.settings.remote
    Heading(s.title, s.subtitle)
    Text(
        s.note,
        color = C.Muted, fontSize = 10.sp, lineHeight = 14.sp,
    )
    val version = app.keys.version
    RemoteAction.entries.forEach { action ->
        val keys = remember(version, all) { app.keys.keysFor(action).joinToString(", ") { it.label(all.keys) } }
        val a = all.remoteActions.of(action)
        val assignFocus = remember { androidx.compose.ui.focus.FocusRequester() }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.weight(1f)) {
                Text(a.label, color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    keys.ifEmpty { s.notAssigned } + if (a.note.isNotEmpty()) "  ·  ${a.note}" else "",
                    color = if (keys.isEmpty()) C.Muted else C.Accent, fontSize = 10.sp,
                )
            }
            PillButton(s.assign, onClick = { app.keys.capturing = action }, modifier = Modifier.focusRequester(assignFocus))
            if (keys.isNotEmpty()) {
                PillButton(all.common.clear, onClick = {
                    // Clear disappears once nothing is assigned; hand focus to Assign first so it
                    // stays on this row instead of jumping to the top of the screen.
                    runCatching { assignFocus.requestFocus() }
                    app.keys.clear(action)
                })
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    PillButton(s.reset, onClick = { app.keys.reset() })

    Spacer(Modifier.height(10.dp))
    ControllersList(app)

    Spacer(Modifier.height(10.dp))
    Heading(s.edgesTitle, s.edgesSubtitle)
    EdgeChoice(s.leftEdge, app.keys.leftEdge) { app.keys.leftEdge = it }
    EdgeChoice(s.rightEdge, app.keys.rightEdge) { app.keys.rightEdge = it }
}

/** What pushing against one edge can do (null = nothing, the cursor just stops). */
private val edgeActions: List<RemoteAction?> = listOf(
    RemoteAction.MENU, RemoteAction.QUICK_HISTORY,
    RemoteAction.BACK, RemoteAction.FORWARD,
    RemoteAction.TABS, RemoteAction.TOP_BAR,
    RemoteAction.HOME, null,
)

@Composable
private fun EdgeChoice(title: String, selected: RemoteAction?, onSelect: (RemoteAction?) -> Unit) {
    val all = texts()
    Label(title)
    edgeActions.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { action ->
                OptionRow(action?.let { all.remoteActions.label(it) } ?: all.settings.remote.nothing, null, action == selected, Modifier.weight(1f)) { onSelect(action) }
            }
        }
    }
}

/** Waiting for a button press to assign (see MainActivity.dispatchKeyEvent). */
@Composable
fun KeyCaptureOverlay(app: HoltApp) {
    val action = app.keys.capturing ?: return
    val all = texts()
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.75f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(C.Panel)
                .padding(28.dp)
                .width(420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(all.settings.remote.pressFor, color = C.Text2, fontSize = 12.sp)
            Text(all.remoteActions.label(action), color = C.Text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                all.settings.remote.pressNote,
                color = C.Muted, fontSize = 11.sp, lineHeight = 15.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}
