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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.i18n.label
import dev.erokhin.holt.web.i18n.note
import dev.erokhin.holt.web.i18n.resources
import dev.erokhin.holt.web.data.RemoteAction
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*
import kotlinx.coroutines.delay

@Composable
internal fun RemoteSection(app: HoltApp) {
    val res = resources()
    Heading(stringResource(R.string.settings_remote_title), stringResource(R.string.settings_remote_subtitle))
    Note(stringResource(R.string.settings_remote_note))
    val version = app.keys.version
    RemoteAction.entries.forEach { action ->
        val keys = remember(version, res) { app.keys.keysFor(action).joinToString(", ") { it.label(res) } }
        val note = action.note?.let { stringResource(it) }
        val assignFocus = remember { androidx.compose.ui.focus.FocusRequester() }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(action.label), color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.Normal)
                Text(
                    keys.ifEmpty { stringResource(R.string.settings_remote_not_assigned) } + if (note != null) "  ·  $note" else "",
                    color = if (keys.isEmpty()) C.Muted else C.Accent, fontSize = 13.sp,
                )
            }
            PillButton(stringResource(R.string.settings_remote_assign), onClick = { app.keys.capturing = action }, modifier = Modifier.focusRequester(assignFocus), large = true)
            if (keys.isNotEmpty()) {
                PillButton(stringResource(R.string.common_clear), large = true, onClick = {
                    // Clear disappears once nothing is assigned; hand focus to Assign first so it
                    // stays on this row instead of jumping to the top of the screen.
                    runCatching { assignFocus.requestFocus() }
                    app.keys.clear(action)
                })
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    PillButton(stringResource(R.string.settings_remote_reset), onClick = { app.keys.reset() }, large = true)

    Spacer(Modifier.height(10.dp))
    ControllersList(app)

    Spacer(Modifier.height(10.dp))
    Heading(stringResource(R.string.settings_remote_edges_title), stringResource(R.string.settings_remote_edges_subtitle))
    EdgeChoice(stringResource(R.string.settings_remote_left_edge), app.keys.leftEdge) { app.keys.leftEdge = it }
    EdgeChoice(stringResource(R.string.settings_remote_right_edge), app.keys.rightEdge) { app.keys.rightEdge = it }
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
    Label(title)
    edgeActions.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            pair.forEach { action ->
                OptionRow(stringResource(action?.label ?: R.string.settings_remote_nothing), null, action == selected, Modifier.weight(1f)) { onSelect(action) }
            }
        }
    }
}

/** Waiting for a button press to assign (see MainActivity.dispatchKeyEvent). */
@Composable
fun KeyCaptureOverlay(app: HoltApp) {
    val action = app.keys.capturing ?: return
    // A while without any press: the button may be one the TV keeps for itself.
    var waited by remember(action) { mutableStateOf(false) }
    LaunchedEffect(action) {
        delay(NOTHING_ARRIVED_MS)
        waited = true
    }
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
            Text(stringResource(R.string.settings_remote_press_for), color = C.Text2, fontSize = 12.sp)
            Text(stringResource(action.label), color = C.Text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                stringResource(R.string.settings_remote_press_note),
                color = C.Muted, fontSize = 11.sp, lineHeight = 15.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            if (waited) {
                Text(
                    stringResource(R.string.settings_remote_press_nothing),
                    color = C.Accent, fontSize = 11.sp, lineHeight = 15.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

private const val NOTHING_ARRIVED_MS = 8_000L
