package dev.erokhin.holt.web.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.data.PageEntry
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*
import dev.erokhin.holt.web.util.hostOf
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class Range(val label: String) { ALL("All time"), TODAY("Today"), WEEK("Last 7 days"), LIKES("Likes only") }

private sealed interface HistoryItem {
    data class Header(val label: String) : HistoryItem
    data class Row(val entry: PageEntry, val liked: Boolean) : HistoryItem
}

@Composable
fun HistoryScreen(app: HoltApp) {
    var query by remember { mutableStateOf("") }
    var range by remember { mutableStateOf(if (app.nav.historyLikesOnly) Range.LIKES else Range.ALL) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmCookies by remember { mutableStateOf(false) }
    val version = app.library.version
    val firstRow = remember { FocusRequester() }

    val items = remember(version, query, range) { buildItems(app, query, range) }

    Column(
        Modifier
            .fillMaxSize()
            .background(C.Bg)
            .padding(horizontal = 100.dp, vertical = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconCircle(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = { app.nav.leaveSecondary() })
            Spacer(Modifier.width(12.dp))
            Text(if (range == Range.LIKES) "Likes" else "History", color = C.Text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f))
            HistorySearch(query) { query = it }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Range.entries.forEach { r ->
                val active = r == range
                FocusBox(
                    onClick = { range = r; confirmClear = false },
                    shape = RoundedCornerShape(50),
                    color = if (active) C.Text else C.Surface2,
                    focusedColor = if (active) C.Text else C.Surface3,
                    grow = false,
                ) {
                    Text(
                        r.label,
                        color = if (active) C.Bg else C.Text,
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            PillButton(
                if (confirmCookies) "Press again: sign out of all sites" else "Clear cookies…",
                onClick = {
                    if (confirmCookies) {
                        app.browser.clearAllCookies(); confirmCookies = false
                    } else {
                        confirmCookies = true
                    }
                },
                icon = HoltIcons.Cookie,
                primary = confirmCookies,
            )
            Spacer(Modifier.width(6.dp))
            PillButton(
                if (confirmClear) "Press again to clear all history" else "Clear history…",
                onClick = {
                    if (confirmClear) {
                        app.library.clearHistory(); confirmClear = false
                    } else {
                        confirmClear = true
                    }
                },
                icon = Icons.Filled.Delete,
                primary = confirmClear,
            )
        }

        if (items.isEmpty()) {
            Text(
                if (query.isNotBlank()) "Nothing found" else "Nothing here yet",
                color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 20.dp),
            )
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(5.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            items(items, key = { item ->
                when (item) {
                    is HistoryItem.Header -> "h:" + item.label
                    is HistoryItem.Row -> "r:" + item.entry.url + item.entry.time
                }
            }) { item ->
                when (item) {
                    is HistoryItem.Header -> Text(
                        item.label, color = C.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                    )
                    is HistoryItem.Row -> {
                        val isFirst = item == items.firstOrNull { it is HistoryItem.Row }
                        HistoryRow(app, item.entry, item.liked, range == Range.LIKES, if (isFirst) Modifier.focusRequester(firstRow) else Modifier)
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) { runCatching { firstRow.requestFocus() } }
}

@Composable
private fun HistoryRow(app: HoltApp, entry: PageEntry, liked: Boolean, likesMode: Boolean, modifier: Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        FocusBox(
            onClick = { app.browser.open(entry.url) },
            modifier = modifier.weight(1f).height(38.dp),
            shape = RoundedCornerShape(9.dp),
            grow = false,
        ) {
            Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (likesMode) timeLabel(entry.time) else SimpleDateFormat("HH:mm", Locale.ENGLISH).format(Date(entry.time)),
                    color = C.Muted, fontSize = 10.sp, modifier = Modifier.width(38.dp),
                )
                Spacer(Modifier.width(6.dp))
                Monogram(entry.url, 22.dp)
                Spacer(Modifier.width(11.dp))
                Text(entry.title, color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(7.dp))
                Text(hostOf(entry.url).removePrefix("www."), color = C.Muted, fontSize = 10.sp, maxLines = 1)
                if (liked && !likesMode) {
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Filled.Favorite, "Liked", tint = C.Accent, modifier = Modifier.size(11.dp))
                }
            }
        }
        // Like and remove buttons sit to the right of each row (press ▶).
        IconCircle(
            if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            if (liked) "Remove from likes" else "Like",
            onClick = { app.library.setLiked(entry.url, entry.title, !liked) },
            tint = if (liked) C.Accent else C.Text,
            size = 32.dp,
        )
        IconCircle(HoltIcons.Cookie, "Clear cookies for this site", onClick = { app.browser.clearSiteCookies(hostOf(entry.url)) }, size = 32.dp)
        if (!likesMode) {
            IconCircle(Icons.Filled.Close, "Remove from history", onClick = { app.library.deleteVisit(entry) }, size = 32.dp)
        }
    }
}

@Composable
private fun HistorySearch(query: String, onChange: (String) -> Unit) {
    TvTextField(
        value = query,
        onValueChange = onChange,
        placeholder = "Search history",
        onSubmit = { },
        modifier = Modifier.width(310.dp).height(32.dp),
        keyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
        imeAction = ImeAction.Search,
        leading = { Icon(Icons.Filled.Search, null, tint = C.Muted, modifier = Modifier.size(13.dp)) },
    )
}

private fun buildItems(app: HoltApp, query: String, range: Range): List<HistoryItem> {
    val likedUrls = app.library.likes().map { it.url }.toHashSet()
    if (range == Range.LIKES) {
        return app.library.likes(query).map { HistoryItem.Row(it, true) }
    }
    val startOfToday = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val day = 24 * 60 * 60 * 1000L
    val since = when (range) {
        Range.TODAY -> startOfToday
        Range.WEEK -> startOfToday - 6 * day
        else -> 0L
    }
    val entries = app.library.history(query, since)
    val result = mutableListOf<HistoryItem>()
    var lastLabel = ""
    val dayFormat = SimpleDateFormat("EEEE, d MMMM", Locale.ENGLISH)
    for (e in entries) {
        val label = when {
            e.time >= startOfToday -> "Today"
            e.time >= startOfToday - day -> "Yesterday"
            else -> dayFormat.format(Date(e.time))
        }
        if (label != lastLabel) {
            result.add(HistoryItem.Header(label))
            lastLabel = label
        }
        result.add(HistoryItem.Row(e, e.url in likedUrls))
    }
    return result
}

