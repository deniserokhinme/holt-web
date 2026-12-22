package dev.erokhin.holt.web.ui.downloads

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.data.SavedFile
import dev.erokhin.holt.web.i18n.resources
import dev.erokhin.holt.web.state.DownloadNames
import dev.erokhin.holt.web.state.Downloads
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*

/** Files from sites: the ones still coming (or failed) on top, then what's in the Download folder. */
@Composable
fun DownloadsScreen(app: HoltApp) {
    val downloads = app.downloads
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { downloads.refresh() }

    Column(
        Modifier
            .fillMaxSize()
            .background(C.Bg)
            .padding(horizontal = 100.dp, vertical = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val active = downloads.active.toList()
        val saved = downloads.saved
        val empty = active.isEmpty() && saved.isEmpty()
        Row(verticalAlignment = Alignment.CenterVertically) {
            // With nothing in the list, the focus waits on Back.
            IconCircle(
                Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back), onClick = { app.nav.leaveSecondary() },
                modifier = if (empty) Modifier.focusRequester(first) else Modifier,
            )
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.downloads_title), color = C.Text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        }
        Text(stringResource(R.string.downloads_note), color = C.Muted, fontSize = 13.sp)

        if (empty) {
            Text(stringResource(R.string.downloads_empty), color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 20.dp))
        }

        // Room around the rows for a focused (grown) one.
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 6.dp, horizontal = 6.dp)) {
            items(active, key = { "a:" + it.id }) { item ->
                ActiveRow(app, item, if (item === active.first()) Modifier.focusRequester(first) else Modifier)
            }
            items(saved, key = { "f:" + it.uri }) { file ->
                val isFirst = active.isEmpty() && file === saved.first()
                FileRow(app, file, if (isFirst) Modifier.focusRequester(first) else Modifier)
            }
        }
    }
    // The focused row can go away (finished, deleted): the focus goes to the first one again.
    FocusSoon(first, key = downloads.active.map { it.id } to downloads.saved.map { it.uri })
}

/** A download still coming, or one that failed or was cancelled. */
@Composable
private fun ActiveRow(app: HoltApp, item: Downloads.Item, modifier: Modifier) {
    val context = LocalContext.current
    val status = when (item.status) {
        Downloads.Status.RUNNING -> {
            val got = Formatter.formatShortFileSize(context, item.received)
            item.progress?.let { "${(it * 100).toInt()}% · $got / ${Formatter.formatShortFileSize(context, item.total)}" } ?: got
        }
        Downloads.Status.FAILED -> stringResource(R.string.downloads_status_failed)
        Downloads.Status.CANCELLED -> stringResource(R.string.downloads_status_cancelled)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // Nothing to open yet: OK does nothing while it runs (cancelling is the ✕ next to it);
        // a failed or cancelled one OK takes off the list.
        AccentBox(
            onClick = { if (item.status != Downloads.Status.RUNNING) app.downloads.cancel(item) },
            modifier = modifier.weight(1f).height(56.dp),
            shape = RoundedCornerShape(10.dp),
            color = C.Surface,
            focusScale = 1.02f,
        ) { lit ->
            Column(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalArrangement = Arrangement.Center) {
                RowText(item.name, status, item.status == Downloads.Status.FAILED, lit)
                if (item.status == Downloads.Status.RUNNING) {
                    Spacer(Modifier.height(4.dp))
                    ProgressLine(item.progress, lit = lit)
                }
            }
        }
        IconCircle(
            Icons.Filled.Close,
            stringResource(if (item.status == Downloads.Status.RUNNING) R.string.common_cancel else R.string.downloads_remove),
            onClick = { app.downloads.cancel(item) },
            size = 38.dp,
        )
    }
}

/** A finished file: OK opens it (an APK: the installer). */
@Composable
private fun FileRow(app: HoltApp, file: SavedFile, modifier: Modifier) {
    val context = LocalContext.current
    val res = resources()
    val meta = Formatter.formatShortFileSize(context, file.size) + " · " + timeLabel(file.time, res)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AccentBox(
            onClick = { app.downloads.open(file) },
            modifier = modifier.weight(1f).height(56.dp),
            shape = RoundedCornerShape(10.dp),
            color = C.Surface,
            focusScale = 1.02f,
        ) { lit ->
            Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (DownloadNames.isApk(file.name, file.mime)) HoltIcons.Download else HoltIcons.Lines,
                    null, tint = if (lit) C.OnAccent else C.Text2, modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { RowText(file.name, meta, false, lit) }
            }
        }
        IconCircle(Icons.Filled.Delete, stringResource(R.string.downloads_delete), onClick = { app.downloads.delete(file) }, size = 38.dp)
    }
}

@Composable
private fun RowText(name: String, sub: String, warn: Boolean, lit: Boolean) {
    Text(name, color = if (lit) C.OnAccent else C.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(sub, color = if (lit) C.OnAccent else if (warn) C.Accent else C.Muted, fontSize = 12.sp, maxLines = 1)
}

/**
 * A thin bar; with no size known, a short piece (it still says something is coming). [lit]: on
 * the accent (a focused row), so in its dark ink.
 */
@Composable
fun ProgressLine(progress: Float?, modifier: Modifier = Modifier, lit: Boolean = false) {
    Box(modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(50)).background(if (lit) C.OnAccent.copy(alpha = 0.25f) else C.Surface3)) {
        Box(Modifier.fillMaxWidth(progress ?: 0.15f).height(3.dp).clip(RoundedCornerShape(50)).background(if (lit) C.OnAccent else C.Accent))
    }
}

/** While something downloads: its name and progress in the corner, over everything but full screen. */
@Composable
fun DownloadPill(app: HoltApp) {
    val item = app.downloads.active.firstOrNull { it.status == Downloads.Status.RUNNING } ?: return
    if (app.browser.fullScreen || app.nav.screen == dev.erokhin.holt.web.state.Screen.DOWNLOADS) return
    val count = app.downloads.active.count { it.status == Downloads.Status.RUNNING }
    Box(Modifier.fillMaxSize().padding(end = 24.dp, bottom = 24.dp), contentAlignment = Alignment.BottomEnd) {
        Column(
            Modifier
                .width(240.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(C.Panel)
                .padding(horizontal = 12.dp, vertical = 9.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(HoltIcons.Download, null, tint = C.Text2, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(7.dp))
                Text(item.name, color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                val p = item.progress
                val label = listOfNotNull(p?.let { "${(it * 100).toInt()}%" }, if (count > 1) "+${count - 1}" else null).joinToString(" ")
                if (label.isNotEmpty()) {
                    Spacer(Modifier.width(6.dp))
                    Text(label, color = C.Muted, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(6.dp))
            ProgressLine(item.progress)
        }
    }
}
