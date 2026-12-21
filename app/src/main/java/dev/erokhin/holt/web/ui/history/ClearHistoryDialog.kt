package dev.erokhin.holt.web.ui.history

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.i18n.texts
import dev.erokhin.holt.web.i18n.with
import dev.erokhin.holt.web.state.AutoClear
import dev.erokhin.holt.web.state.HistorySpan
import dev.erokhin.holt.web.ui.components.FocusBox
import dev.erokhin.holt.web.ui.components.FocusSoon
import dev.erokhin.holt.web.ui.components.PillButton
import dev.erokhin.holt.web.ui.settings.OptionRow
import dev.erokhin.holt.web.ui.theme.C

/** Opens [ClearHistoryDialog]; focus comes back here when it closes. */
@Composable
fun ClearHistoryButton(app: HoltApp, text: String, icon: Boolean = false) {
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
    )
}

/**
 * Clear automatically: Never / when Holt Web closes / older than a day, 7 or 30 days, two per
 * row. Picking an age rule deletes what's already older at once.
 */
@Composable
fun AutoClearChoice(app: HoltApp) {
    val s = texts().history
    fun pick(rule: AutoClear) {
        if (rule == app.settings.autoClear) return
        app.settings.changeAutoClear(rule)
        val deleted = app.library.autoClear()
        app.toasts.show(
            when {
                rule == AutoClear.OFF -> s.autoKept
                rule == AutoClear.ON_CLOSE -> s.autoOnCloseToast
                deleted > 0 -> s.autoDeleted.with("pages" to s.pages.count(deleted), "rule" to rule.label(s))
                else -> s.autoLater.with("rule" to rule.label(s))
            },
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AutoClear.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { rule ->
                    OptionRow(
                        rule.label(s),
                        if (rule == AutoClear.OFF) s.keepIt else null,
                        selected = rule == app.settings.autoClear,
                        modifier = Modifier.weight(1f),
                    ) { pick(rule) }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/**
 * Clear history: pick how far back (today, 7 days, 30 days, everything; each with how many visits
 * it covers), then Delete. Likes stay. Back or Cancel closes it.
 */
@Composable
fun ClearHistoryDialog(app: HoltApp) {
    val counts = HistorySpan.entries.associateWith { app.library.historyCount(it) }
    var span by remember { mutableStateOf(HistorySpan.entries.firstOrNull { counts.getValue(it) > 0 } ?: HistorySpan.TODAY) }
    val selectedRow = remember { FocusRequester() }
    val count = counts.getValue(span)
    val t = texts().history

    fun delete() {
        val deleted = app.library.clearHistory(span)
        app.nav.clearHistory = false
        app.toasts.show(
            if (span == HistorySpan.ALL) t.cleared
            else t.deletedSpan.with("pages" to t.pages.count(deleted), "span" to span.label(t)),
        )
    }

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
                .width(420.dp)
                .shadow(24.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(C.Panel)
                .border(1.dp, C.Border, RoundedCornerShape(20.dp))
                .padding(horizontal = 24.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(t.clearTitle, color = C.Text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text(t.clearSubtitle, color = C.Muted, fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            HistorySpan.entries.forEach { s ->
                val n = counts.getValue(s)
                OptionRow(
                    s.label(t),
                    if (n == 0) t.nothing else t.pages.count(n),
                    selected = s == span,
                    modifier = if (s == span) Modifier.focusRequester(selectedRow) else Modifier,
                ) { span = s }
            }
            if (app.settings.saveHistory) {
                Spacer(Modifier.height(10.dp))
                Text(t.autoClear, color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                AutoClearChoice(app)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Spacer(Modifier.weight(1f))
                PillButton(texts().common.cancel, onClick = { app.nav.clearHistory = false })
                PillButton(
                    if (count == 0) t.nothingToDelete else t.delete.with("pages" to t.pages.count(count)),
                    onClick = ::delete,
                    icon = Icons.Filled.Delete,
                    primary = true,
                    enabled = count > 0,
                )
            }
        }
    }
    FocusSoon(selectedRow)
}

