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
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.state.Updater.State
import dev.erokhin.holt.web.ui.components.FocusSoon
import dev.erokhin.holt.web.ui.components.PillButton
import dev.erokhin.holt.web.ui.theme.C
import dev.erokhin.holt.web.ui.theme.HoltIcons

/** Settings → About: check for a new version by hand. */
@Composable
internal fun CheckForUpdatesButton(app: HoltApp) {
    val state = app.updates.state
    PillButton(
        stringResource(if (state is State.Checking) R.string.updates_checking else R.string.updates_check),
        // Stays focusable while checking (OK does nothing then), so the focus isn't lost.
        onClick = { if (state !is State.Checking) app.updates.check(manual = true) },
        large = true,
    )
}

/** What the last check found: a newer version to open, "latest", or what went wrong. */
@Composable
internal fun UpdateStatus(app: HoltApp) {
    val updates = app.updates
    val state = updates.state
    val release = updates.release
    if (release != null && state !is State.Failed) {
        PillButton(stringResource(R.string.updates_is_out, release.version), onClick = { updates.openDialog() }, icon = HoltIcons.Download, primary = true, large = true)
    } else {
        Text(
            when (state) {
                is State.UpToDate -> stringResource(R.string.updates_up_to_date)
                is State.Failed -> state.message
                else -> ""
            },
            color = C.Text2,
            fontSize = 13.sp,
            maxLines = 2,
        )
    }
}

/** Whether to ask GitHub by itself once a day. */
@Composable
internal fun AutoCheckOption(app: HoltApp) {
    val updates = app.updates
    OptionRow(
        stringResource(R.string.updates_auto),
        stringResource(R.string.updates_auto_note),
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
            Text(stringResource(R.string.updates_you_have, updates.current) + size, color = C.Text2, fontSize = 13.sp)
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
            Text(stringResource(R.string.updates_data_stays), color = C.Text2, fontSize = 12.sp)

            when (state) {
                is State.Downloading -> Progress(stringResource(R.string.updates_downloading, (state.progress * 100).toInt()), state.progress)
                is State.Installing -> Progress(stringResource(R.string.updates_installing), null)
                is State.Failed -> Text(state.message, color = C.Text, fontSize = 13.sp)
                else -> Unit
            }

            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                when (state) {
                    is State.Downloading -> PillButton(stringResource(R.string.common_cancel), onClick = { updates.cancel() }, modifier = Modifier.focusRequester(main))
                    is State.Installing -> PillButton(stringResource(R.string.common_close), onClick = { updates.closeDialog() }, modifier = Modifier.focusRequester(main))
                    else -> {
                        PillButton(stringResource(R.string.updates_later), onClick = { updates.closeDialog() })
                        Spacer(Modifier.width(8.dp))
                        PillButton(
                            stringResource(if (state is State.Failed) R.string.updates_try_again else R.string.updates_update),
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
        Text(label, color = C.Text, fontSize = 13.sp)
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
