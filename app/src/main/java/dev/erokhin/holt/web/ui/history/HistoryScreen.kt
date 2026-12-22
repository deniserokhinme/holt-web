package dev.erokhin.holt.web.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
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
import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.i18n.locale
import dev.erokhin.holt.web.i18n.resources
import dev.erokhin.holt.web.data.PageEntry
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*
import dev.erokhin.holt.web.util.hostOf
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class Range(@StringRes val label: Int) {
    ALL(R.string.history_all_time), TODAY(R.string.history_span_today), WEEK(R.string.history_span_week), LIKES(R.string.history_likes_only),
}

private sealed interface HistoryItem {
    data class Header(val label: String) : HistoryItem
    data class Row(val entry: PageEntry, val liked: Boolean) : HistoryItem
}

@Composable
fun HistoryScreen(app: HoltApp) {
    var query by remember { mutableStateOf("") }
    var range by remember { mutableStateOf(if (app.nav.historyLikesOnly) Range.LIKES else Range.ALL) }
    var confirmCookies by remember { mutableStateOf(false) }
    val version = app.library.version
    val firstRow = remember { FocusRequester() }
    val res = resources()

    val items = remember(version, query, range, res) { buildItems(app, query, range, res) }

    Column(
        Modifier
            .fillMaxSize()
            .background(C.Bg)
            .padding(horizontal = 100.dp, vertical = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconCircle(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back), onClick = { app.nav.leaveSecondary() })
            Spacer(Modifier.width(12.dp))
            Text(stringResource(if (range == Range.LIKES) R.string.history_likes_title else R.string.history_title), color = C.Text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f))
            HistorySearch(query) { query = it }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // The ranges take what the buttons on the right leave, and scroll sideways when that's
            // not enough (long German or Polish names, the longer "press again" button).
            Row(
                Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
                    // Room for a focused (grown) one.
                    .padding(vertical = 4.dp, horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
            // Like the sections in Settings: the others plain, the chosen one grey, the focused one
            // in the accent.
            Range.entries.forEach { r ->
                val active = r == range
                AccentBox(
                    onClick = { range = r },
                    shape = RoundedCornerShape(50),
                    active = active,
                ) { lit ->
                    Text(
                        stringResource(r.label),
                        color = if (lit) C.OnAccent else C.Text,
                        fontSize = 14.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                }
            }
            }
            Spacer(Modifier.width(16.dp))
            PillButton(
                stringResource(if (confirmCookies) R.string.history_confirm_cookies else R.string.history_clear_cookies),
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
            ClearHistoryButton(app, stringResource(R.string.history_clear_button), icon = true)
        }

        if (items.isEmpty()) {
            Text(
                stringResource(if (query.isNotBlank()) R.string.history_nothing_found else R.string.history_nothing_yet),
                color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 20.dp),
            )
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            // Room for a focused (grown) row.
            contentPadding = PaddingValues(vertical = 6.dp, horizontal = 6.dp),
        ) {
            items(items, key = { item ->
                when (item) {
                    is HistoryItem.Header -> "h:" + item.label
                    is HistoryItem.Row -> "r:" + item.entry.url + item.entry.time
                }
            }) { item ->
                when (item) {
                    is HistoryItem.Header -> Text(
                        item.label, color = C.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold,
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
    val res = resources()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AccentBox(
            onClick = { app.browser.open(entry.url) },
            modifier = modifier.weight(1f).height(46.dp),
            shape = RoundedCornerShape(10.dp),
            color = C.Surface,
            // A wide row grows less.
            focusScale = 1.02f,
        ) { lit ->
            val muted = if (lit) C.OnAccent else C.Muted
            Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (likesMode) timeLabel(entry.time, res) else SimpleDateFormat("HH:mm", Locale.ENGLISH).format(Date(entry.time)),
                    color = muted, fontSize = 12.sp, maxLines = 1, modifier = Modifier.width(if (likesMode) 72.dp else 44.dp),
                )
                Spacer(Modifier.width(8.dp))
                Monogram(entry.url, 24.dp)
                Spacer(Modifier.width(12.dp))
                Text(entry.title, color = if (lit) C.OnAccent else C.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                Text(hostOf(entry.url).removePrefix("www."), color = muted, fontSize = 12.sp, maxLines = 1)
                if (liked && !likesMode) {
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Filled.Favorite, stringResource(R.string.menu_liked), tint = if (lit) C.OnAccent else C.Accent, modifier = Modifier.size(16.dp))
                }
            }
        }
        // Like and remove buttons sit to the right of each row (press ▶).
        IconCircle(
            if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            stringResource(if (liked) R.string.bar_unlike else R.string.bar_like),
            onClick = { app.library.setLiked(entry.url, entry.title, !liked) },
            tint = if (liked) C.Accent else C.Text,
            size = 38.dp,
        )
        IconCircle(HoltIcons.Cookie, stringResource(R.string.history_clear_site_cookies), onClick = { app.browser.clearSiteCookies(hostOf(entry.url)) }, size = 38.dp)
        if (!likesMode) {
            IconCircle(Icons.Filled.Close, stringResource(R.string.history_remove_visit), onClick = { app.library.deleteVisit(entry) }, size = 38.dp)
        }
    }
}

@Composable
private fun HistorySearch(query: String, onChange: (String) -> Unit) {
    TvTextField(
        value = query,
        onValueChange = onChange,
        placeholder = stringResource(R.string.history_search),
        onSubmit = { },
        modifier = Modifier.width(310.dp).height(40.dp),
        fontSize = 14.sp,
        fillFocus = true,
        keyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
        imeAction = ImeAction.Search,
        leading = { Icon(Icons.Filled.Search, null, tint = C.Muted, modifier = Modifier.size(16.dp)) },
    )
}

private fun buildItems(app: HoltApp, query: String, range: Range, res: Resources): List<HistoryItem> {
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
    val dayFormat = SimpleDateFormat(res.getString(R.string.history_day_format), res.locale)
    for (e in entries) {
        val label = when {
            e.time >= startOfToday -> res.getString(R.string.history_span_today)
            e.time >= startOfToday - day -> res.getString(R.string.history_yesterday)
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

