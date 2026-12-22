package dev.erokhin.holt.web.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.state.AutoClear
import dev.erokhin.holt.web.state.HistorySpan
import dev.erokhin.holt.web.ui.components.DialogCard
import dev.erokhin.holt.web.ui.components.FocusSoon
import dev.erokhin.holt.web.ui.components.PillButton
import dev.erokhin.holt.web.ui.settings.ChoiceGrid
import dev.erokhin.holt.web.ui.settings.OptionRow
import dev.erokhin.holt.web.ui.theme.C

/** Opens [ClearHistoryDialog]; focus comes back here when it closes. */
@Composable
fun ClearHistoryButton(app: HoltApp, text: String, icon: Boolean = false, large: Boolean = false) {
    val self = remember { FocusRequester() }
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(app.nav.clearHistory) {
        if (!app.nav.clearHistory && opened) {
            opened = false
            runCatching { self.requestFocus() }
        }
    }
    PillButton(
        text,
        onClick = { opened = true; app.nav.clearHistory = true },
        modifier = Modifier.focusRequester(self),
        icon = if (icon) Icons.Filled.Delete else null,
        large = large,
    )
}

/**
 * Clear automatically: Never / when Holt Web closes / older than a day, 7 or 30 days, two per
 * row. Picking an age rule deletes what's already older at once.
 */
@Composable
fun AutoClearChoice(app: HoltApp, gap: Dp = 8.dp) {
    fun pick(rule: AutoClear) {
        if (rule == app.settings.autoClear) return
        app.settings.changeAutoClear(rule)
        val deleted = app.library.autoClear()
        app.toasts.show {
            when {
                rule == AutoClear.OFF -> getString(R.string.history_auto_kept)
                rule == AutoClear.ON_CLOSE -> getString(R.string.history_auto_on_close_toast)
                deleted > 0 -> getString(
                    R.string.history_auto_deleted,
                    getQuantityString(R.plurals.history_pages, deleted, deleted),
                    getString(rule.label),
                )
                else -> getString(R.string.history_auto_later, getString(rule.label))
            }
        }
    }
    // As tall as each other in a row (one has a note under its title).
    ChoiceGrid(AutoClear.entries, gap) { rule ->
        OptionRow(
            stringResource(rule.label),
            if (rule == AutoClear.OFF) stringResource(R.string.history_keep_it) else null,
            selected = rule == app.settings.autoClear,
        ) { pick(rule) }
    }
}

/**
 * Clear history: pick how far back (today, 7 days, 30 days, everything; each with how many visits
 * it covers), then Delete. Likes stay. Back or Cancel closes it.
 */
@Composable
fun ClearHistoryDialog(app: HoltApp) {
    // Counted once, and again only when the history changes (not on every pick).
    val counts = remember(app.library.historyVersion) { HistorySpan.entries.associateWith { app.library.historyCount(it) } }
    var span by remember { mutableStateOf(HistorySpan.entries.firstOrNull { counts.getValue(it) > 0 } ?: HistorySpan.TODAY) }
    val selectedRow = remember { FocusRequester() }
    val count = counts.getValue(span)
    fun delete() {
        val deleted = app.library.clearHistory(span)
        app.nav.clearHistory = false
        app.toasts.show {
            if (span == HistorySpan.ALL) getString(R.string.history_cleared)
            else getString(
                R.string.history_deleted_span,
                getQuantityString(R.plurals.history_pages, deleted, deleted),
                getString(span.label),
            )
        }
    }

    DialogCard(width = 420.dp) {
        Text(stringResource(R.string.history_clear_title), color = C.Text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Text(stringResource(R.string.history_clear_subtitle), color = C.Muted, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        HistorySpan.entries.forEach { s ->
            val n = counts.getValue(s)
            OptionRow(
                stringResource(s.label),
                if (n == 0) stringResource(R.string.history_nothing) else pluralStringResource(R.plurals.history_pages, n, n),
                selected = s == span,
                modifier = if (s == span) Modifier.focusRequester(selectedRow) else Modifier,
            ) { span = s }
        }
        if (app.settings.saveHistory) {
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.history_auto_clear), color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            AutoClearChoice(app)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Spacer(Modifier.weight(1f))
            PillButton(stringResource(R.string.common_cancel), onClick = { app.nav.clearHistory = false })
            PillButton(
                if (count == 0) stringResource(R.string.history_nothing_to_delete)
                else stringResource(R.string.history_delete, pluralStringResource(R.plurals.history_pages, count, count)),
                onClick = ::delete,
                icon = Icons.Filled.Delete,
                primary = true,
                enabled = count > 0,
            )
        }
    }
    FocusSoon(selectedRow)
}
