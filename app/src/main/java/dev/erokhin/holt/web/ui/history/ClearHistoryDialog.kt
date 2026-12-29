package dev.erokhin.holt.web.ui.history

import android.os.SystemClock
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.state.AutoClear
import dev.erokhin.holt.web.state.HistorySpan
import dev.erokhin.holt.web.ui.components.AccentBox
import dev.erokhin.holt.web.ui.components.DialogCard
import dev.erokhin.holt.web.ui.components.FocusSoon
import dev.erokhin.holt.web.ui.components.PillButton
import dev.erokhin.holt.web.ui.settings.ChoiceGrid
import dev.erokhin.holt.web.ui.settings.OptionRow
import dev.erokhin.holt.web.ui.settings.TileColor
import dev.erokhin.holt.web.ui.theme.C

/**
 * Opens [ClearHistoryDialog], or says there's nothing to delete. Never turned off: deleting
 * everything would take the focus away from it just as the dialog closes and gives it back
 * (see ui/components/LayerFocus).
 */
@Composable
fun ClearHistoryButton(app: HoltApp, text: String, icon: Boolean = false, large: Boolean = false) {
    PillButton(
        text,
        onClick = {
            if (app.library.historyCount(HistorySpan.ALL) > 0) app.nav.clearHistory = true
            else app.toasts.show(R.string.history_nothing_yet)
        },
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
 * Clear history: today, 7 days, 30 days, everything, each with how many visits it covers. A row
 * is the action itself: OK asks "Again: delete 4 pages", a second OK deletes, leaving the row
 * takes the question back (as Clear cookies does). Rows with nothing in them are skipped. Likes
 * stay; Back closes it. Clear automatically is set in Settings → Sites & data, only named here.
 */
@Composable
fun ClearHistoryDialog(app: HoltApp) {
    // Counted once, and again only when the history changes.
    val counts = remember(app.library.historyVersion) { HistorySpan.entries.associateWith { app.library.historyCount(it) } }
    val firstSpan = HistorySpan.entries.firstOrNull { counts.getValue(it) > 0 }
    val first = remember { FocusRequester() }
    fun delete(span: HistorySpan) {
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
            SpanRow(
                s,
                counts.getValue(s),
                if (s == firstSpan) Modifier.focusRequester(first) else Modifier,
            ) { delete(s) }
        }
        // Nothing is saved with history off, so there's no rule to name.
        if (app.settings.saveHistory) {
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.history_auto_note, stringResource(app.settings.autoClear.label)),
                color = C.Muted,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
    }
    // Emptied while open (auto clear): nothing left to focus or delete.
    LaunchedEffect(firstSpan) { if (firstSpan == null) app.nav.clearHistory = false }
    if (firstSpan != null) FocusSoon(first)
}

/** Second presses closer than this are one press bouncing (TV remotes do), not a yes. */
private const val CONFIRM_GAP_MS = 400L

/** A span and how many visits it holds; the first OK asks, the second deletes. */
@Composable
private fun SpanRow(span: HistorySpan, count: Int, modifier: Modifier, onDelete: () -> Unit) {
    var armed by remember { mutableStateOf(false) }
    var armedAt by remember { mutableLongStateOf(0L) }
    val pages = pluralStringResource(R.plurals.history_pages, count, count)
    AccentBox(
        onClick = {
            val now = SystemClock.uptimeMillis()
            if (!armed) {
                armed = true
                armedAt = now
            } else if (now - armedAt >= CONFIRM_GAP_MS) {
                armed = false
                onDelete()
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .onFocusChanged { if (!it.hasFocus) armed = false },
        shape = RoundedCornerShape(12.dp),
        color = TileColor,
        enabled = count > 0,
        focusScale = 1.02f,
    ) { lit ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (armed) {
                Icon(Icons.Filled.Delete, null, tint = C.ink(lit), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(R.string.history_confirm_delete, pages),
                    color = C.ink(lit),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            } else {
                val rest = if (count > 0) C.Text else C.Muted
                Text(stringResource(span.label), color = C.ink(lit, rest), fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text(
                    if (count > 0) pages else stringResource(R.string.history_nothing),
                    color = C.ink(lit, if (count > 0) C.Text2 else C.Muted),
                    fontSize = 14.sp,
                )
            }
        }
    }
}
