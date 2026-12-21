package dev.erokhin.holt.web.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.i18n.texts
import dev.erokhin.holt.web.i18n.with
import dev.erokhin.holt.web.state.Updater.State
import dev.erokhin.holt.web.ui.components.FocusSoon
import dev.erokhin.holt.web.ui.components.PillButton
import dev.erokhin.holt.web.ui.theme.C
import dev.erokhin.holt.web.ui.theme.HoltIcons

/** Settings → About: check for a new version by hand. */
@Composable
internal fun CheckForUpdatesButton(app: HoltApp) {
    val state = app.updates.state
    val s = texts().updates
    PillButton(
        if (state is State.Checking) s.checking else s.check,
        onClick = { app.updates.check(manual = true) },
        enabled = state !is State.Checking,
    )
}

/** What the last check found: a newer version to open, "latest", or what went wrong. */
@Composable
internal fun UpdateStatus(app: HoltApp) {
    val updates = app.updates
    val state = updates.state
    val release = updates.release
    val s = texts().updates
    if (release != null && state !is State.Failed) {
        PillButton(s.isOut.with("version" to release.version), onClick = { updates.openDialog() }, icon = HoltIcons.Download, primary = true)
    } else {
        Text(
            when (state) {
                is State.UpToDate -> s.upToDate
                is State.Failed -> state.message
                else -> ""
            },
            color = C.Text2,
            fontSize = 11.sp,
            maxLines = 2,
        )
    }
}

/** Whether to ask GitHub by itself once a day. */
@Composable
internal fun AutoCheckOption(app: HoltApp) {
    val updates = app.updates
    val s = texts().updates
    OptionRow(
        s.auto,
        s.autoNote,
        updates.autoCheck,
    ) { updates.changeAutoCheck(!updates.autoCheck) }
}

/** The new version: what's in it, and Update. Back or Later closes it. */
@Composable
fun UpdateDialog(app: HoltApp) {
    val updates = app.updates
    val release = updates.release ?: return
    val state = updates.state
    val main = remember { FocusRequester() }
    val all = texts()
    val s = all.updates
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .focusProperties { onExit = { cancelFocusChange() } }
                .focusGroup()
                .width(480.dp)
                .shadow(24.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(C.Panel)
                .border(1.dp, C.Border, RoundedCornerShape(20.dp))
                .padding(horizontal = 24.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Holt Web ${release.version}", color = C.Text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            val size = if (release.size > 0) " · ${release.size / (1024 * 1024)} MB" else ""
            Text(s.youHave.with("version" to updates.current) + size, color = C.Muted, fontSize = 11.sp)
            if (release.notes.isNotBlank()) {
                Text(
                    release.notes,
                    color = C.Text2,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(s.dataStays, color = C.Muted, fontSize = 10.5.sp)

            when (state) {
                is State.Downloading -> Progress(s.downloading.with("percent" to (state.progress * 100).toInt()), state.progress)
                is State.Installing -> Progress(s.installing, null)
                is State.Failed -> Text(state.message, color = C.Text, fontSize = 11.sp)
                else -> Unit
            }

            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                when (state) {
                    is State.Downloading -> PillButton(all.common.cancel, onClick = { updates.cancel() }, modifier = Modifier.focusRequester(main))
                    is State.Installing -> PillButton(all.common.close, onClick = { updates.closeDialog() }, modifier = Modifier.focusRequester(main))
                    else -> {
                        PillButton(s.later, onClick = { updates.closeDialog() })
                        Spacer(Modifier.width(8.dp))
                        PillButton(
                            if (state is State.Failed) s.tryAgain else s.update,
                            onClick = { updates.update() },
                            modifier = Modifier.focusRequester(main),
                            icon = HoltIcons.Download,
                            primary = true,
                        )
                    }
                }
            }
        }
    }
    // The buttons change with the state: keep the focus on the main one.
    FocusSoon(main, key = state::class)
}

@Composable
private fun Progress(label: String, fraction: Float?) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = C.Text, fontSize = 11.sp)
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(C.Surface3)) {
            Box(
                Modifier
                    .fillMaxWidth(fraction ?: 1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (fraction == null) C.Accent.copy(alpha = 0.5f) else C.Accent),
            )
        }
    }
}
