package dev.erokhin.holt.web.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.state.HoltDrop
import dev.erokhin.holt.web.ui.components.PillButton
import dev.erokhin.holt.web.ui.theme.C
import dev.erokhin.holt.web.ui.theme.HoltIcons

/**
 * Settings → Holt Drop, laid out like About: the name (and installed version) opens its GitHub
 * page, the one thing to do with it sits on the right, what it does below.
 */
@Composable
internal fun HoltDropSection(app: HoltApp) {
    val d = app.holtDrop
    LaunchedEffect(Unit) { d.checkLatest() }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        GitHubTitle(listOfNotNull("Holt Drop", d.installed).joinToString(" "), stringResource(R.string.holt_drop_github)) { app.browser.open(HoltDrop.PAGE) }
        Spacer(Modifier.weight(1f))
        HoltDropButton(app)
    }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.offset(y = (-6).dp)) {
        Text(stringResource(R.string.holt_drop_subtitle), color = C.Muted, fontSize = 11.sp, lineHeight = 15.sp)
        if (d.busy) Text(stringResource(R.string.holt_drop_confirm), color = C.Muted, fontSize = 11.sp, lineHeight = 15.sp)
        HoltDropProblem(app)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Way(stringResource(R.string.holt_drop_quick_share), stringResource(R.string.holt_drop_quick_share_note))
        Way(stringResource(R.string.holt_drop_local_send), stringResource(R.string.holt_drop_local_send_note))
        Text(stringResource(R.string.holt_drop_with_web), color = C.Muted, fontSize = 11.sp, lineHeight = 15.sp)
    }
}

/** One way to send to the TV: its name, then how. */
@Composable
private fun Way(name: String, how: String) {
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = C.Text, fontWeight = FontWeight.Bold)) { append(name) }
            append(" — ")
            append(how)
        },
        color = C.Muted, fontSize = 11.sp, lineHeight = 15.sp,
    )
}

/**
 * The one thing to do with Holt Drop right now: install it, update it, or open it; while it's
 * being fetched or installed, how far along it is. Also in the intro's Holt Drop card.
 */
@Composable
fun HoltDropButton(app: HoltApp) {
    val d = app.holtDrop
    when (val st = d.state) {
        HoltDrop.State.Checking -> Text(stringResource(R.string.holt_drop_checking), color = C.Muted, fontSize = 11.sp)
        is HoltDrop.State.Downloading ->
            Text(stringResource(R.string.holt_drop_downloading, (st.progress * 100).toInt()), color = C.Muted, fontSize = 11.sp)
        HoltDrop.State.Installing -> Text(stringResource(R.string.holt_drop_installing), color = C.Muted, fontSize = 11.sp)
        else -> {
            val latest = d.latest
            when {
                d.installed == null -> PillButton(stringResource(R.string.holt_drop_install), onClick = { d.install() }, icon = HoltIcons.Download, primary = true)
                d.updatable && latest != null ->
                    PillButton(stringResource(R.string.holt_drop_update, latest.version), onClick = { d.install() }, icon = HoltIcons.Download, primary = true)
                else -> PillButton(stringResource(R.string.holt_drop_open), onClick = { d.open() })
            }
        }
    }
}

/** What went wrong with the last install, if anything. */
@Composable
fun HoltDropProblem(app: HoltApp) {
    val failed = app.holtDrop.state as? HoltDrop.State.Failed ?: return
    Text(failed.message, color = C.Red, fontSize = 11.sp)
}
