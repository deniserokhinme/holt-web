package dev.erokhin.holt.web.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.data.PageEntry
import dev.erokhin.holt.web.data.WatchEntry
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.i18n.resources
import dev.erokhin.holt.web.util.clockText
import androidx.compose.material.icons.filled.PlayArrow
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*
import dev.erokhin.holt.web.util.hostOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/** Left and right margin of the home screen (rows of cards scroll under it). */
private val Margin = 58.dp

/** Space above the card rows where snow caps and snowmen can stand. */
private val SnowRoom = 24.dp

/** Draws [room] higher and takes [room] less height, so the extra top padding overlaps what's above. */
private fun Modifier.pullUp(room: androidx.compose.ui.unit.Dp) = layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val px = room.roundToPx()
    layout(p.width, (p.height - px).coerceAtLeast(0)) { p.place(0, -px) }
}

@Composable
fun HomeScreen(app: HoltApp) {
    val res = resources()
    val likes = remember(app.library.likesVersion) { app.library.likes() }
    val recent = remember(app.library.historyVersion) { app.library.recent(6) }
    // Continue watching (only while it's on): unfinished videos lead the History row.
    val watchingVersion = app.watching.version
    val watchingOn = app.settings.saveHistory && app.settings.rememberVideos
    val watching = remember(watchingVersion, watchingOn) { if (watchingOn) app.watching.list(8) else emptyList() }
    val firstFocus = remember { FocusRequester() }
    val searchFocus = remember { FocusRequester() }
    // The page view is laid out under the home screen, so its shape is known here.
    val cardAspect = remember { app.engine.pageAspect }

    Box(Modifier.fillMaxSize()) {
    HomeBackground(app)
    Column(Modifier.fillMaxSize().padding(top = 27.dp, bottom = 20.dp)) {
        Header(app)
        Spacer(Modifier.height(24.dp))
        SearchBar(app, Modifier.padding(horizontal = Margin).focusRequester(searchFocus))

        // Likes. Rows span the full width so a focused (grown) card isn't clipped at the margin.
        Spacer(Modifier.height(51.dp))
        RowTitle(stringResource(R.string.home_likes), Icons.Outlined.FavoriteBorder)
        if (likes.isEmpty()) {
            Text(
                stringResource(R.string.home_likes_empty),
                color = C.Muted,
                fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = Margin, vertical = 23.dp).height(110.dp - 30.dp),
            )
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                // Extra room on top (pulled back up by the offset) for the snow piling up above the cards.
                contentPadding = PaddingValues(start = Margin, end = Margin, top = 15.dp + SnowRoom, bottom = 15.dp),
                modifier = Modifier.pullUp(SnowRoom),
            ) {
                items(likes, key = { it.url }) { entry ->
                    val mod = if (entry.url == likes[0].url) Modifier.focusRequester(firstFocus) else Modifier
                    LikeCard(entry, app.library.thumbnails.get(entry.url), cardAspect, Modifier.snowCap(app.settings.showChristmas).then(mod)) { app.browser.open(entry.url) }
                }
            }
        }

        // History
        Spacer(Modifier.height(14.dp))
        RowTitle(stringResource(if (watching.isEmpty()) R.string.home_history else R.string.home_watching_history), HoltIcons.History)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            // Extra room on top (pulled back up by the offset) for the snow piling up above the cards.
                contentPadding = PaddingValues(start = Margin, end = Margin, top = 15.dp + SnowRoom, bottom = 15.dp),
                modifier = Modifier.pullUp(SnowRoom),
        ) {
            items(watching, key = { "watch:" + it.url }) { entry ->
                WatchCard(entry, snow = app.settings.showChristmas) {
                    app.watching.continueOn(entry.url)
                    app.browser.open(entry.url)
                }
            }
            items(recent, key = { it.url + it.time }) { entry ->
                HistoryCard(entry.title.ifBlank { hostOf(entry.url) }, "${hostOf(entry.url).removePrefix("www.")} · ${timeLabel(entry.time, res)}", snow = app.settings.showChristmas) {
                    app.browser.open(entry.url)
                }
            }
            item {
                HistoryCard(stringResource(R.string.home_all_history), stringResource(R.string.home_all_history_note), HoltIcons.History, snow = app.settings.showChristmas) { app.nav.showHistory() }
            }
        }

        Spacer(Modifier.weight(1f))
        Row(Modifier.padding(horizontal = Margin), horizontalArrangement = Arrangement.spacedBy(33.dp)) {
            KeyHint(stringResource(R.string.home_key_ok), stringResource(R.string.home_key_ok_note))
            KeyHint(stringResource(R.string.home_key_arrows), stringResource(R.string.home_key_arrows_note))
            KeyHint(stringResource(R.string.home_key_menu), stringResource(R.string.home_key_menu_note))
            KeyHint(stringResource(R.string.home_key_back), stringResource(R.string.home_key_back_note))
        }
    }
    if (app.settings.showChristmas) Snowfall()
    }

    LaunchedEffect(Unit) {
        runCatching { if (likes.isNotEmpty()) firstFocus.requestFocus() else searchFocus.requestFocus() }
    }
}

@Composable
private fun Header(app: HoltApp) {
    Row(Modifier.padding(horizontal = Margin).height(40.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(10.5.dp)).background(C.Brand),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_holt_mark), null, tint = Color.White, modifier = Modifier.size(40.dp))
            }
            if (app.settings.showChristmas) {
                ChristmasHat(
                    Modifier
                        .size(30.dp, 24.dp)
                        .offset(x = (-9).dp, y = (-15).dp)
                        .graphicsLayer { rotationZ = -18f },
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text("Holt Web", color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.weight(1f))
        // A newer Holt Web on GitHub (until "Later").
        val update = app.updates.offered
        if (update != null) {
            PillButton(stringResource(R.string.home_update_to, update.version), onClick = { app.updates.openDialog() }, icon = HoltIcons.Download, primary = true, large = true)
            Spacer(Modifier.width(14.dp))
        }
        // Open tabs live behind the home screen; this is the way back to them.
        val tabs = app.browser.tabs.count { it.hasPage }
        if (tabs > 0) {
            PillButton(pluralStringResource(R.plurals.home_tabs, tabs, tabs), onClick = { app.browser.showTabs() }, icon = HoltIcons.Tabs, large = true)
            Spacer(Modifier.width(14.dp))
        }
        PillButton(stringResource(R.string.home_history), onClick = { app.nav.showHistory() }, icon = HoltIcons.History, large = true)
        Spacer(Modifier.width(14.dp))
        IconCircle(HoltIcons.Download, stringResource(R.string.menu_downloads), onClick = { app.nav.showDownloads() }, size = 40.dp)
        Spacer(Modifier.width(14.dp))
        IconCircle(Icons.Outlined.Settings, stringResource(R.string.home_settings), onClick = { app.nav.showSettings() }, size = 40.dp)
        Spacer(Modifier.width(36.dp))
        Clock()
    }
}

@Composable
private fun RowTitle(text: String, icon: ImageVector) {
    Row(Modifier.padding(horizontal = Margin), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = C.Text, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(9.dp))
        Text(text, color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

/** Liked site: a screenshot of the page (once we have one) with the title over a dark gradient. */
@Composable
private fun LikeCard(entry: PageEntry, thumbnail: ImageBitmap?, aspect: Float, modifier: Modifier, onClick: () -> Unit) {
    val res = resources()
    FocusBox(
        onClick = onClick,
        // Shaped like the page, so its screenshot fits whole.
        modifier = modifier.size(width = 110.dp * aspect, height = 110.dp),
        shape = RoundedCornerShape(12.dp),
        color = C.Card,
        focusedColor = C.Card,
        focusScale = 1.1f,
    ) {
        if (thumbnail != null) {
            Image(
                thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)))),
        )
        Column(
            Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Text(
                entry.title.ifBlank { hostOf(entry.url) },
                color = Color(0xFFEFF1F6),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "${hostOf(entry.url).removePrefix("www.")} · ${timeLabel(entry.time, res)}",
                color = Color(0xFFEFF1F6).copy(alpha = 0.6f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HistoryCard(title: String, sub: String, icon: ImageVector? = null, snow: Boolean = false, onClick: () -> Unit) {
    AccentBox(
        onClick = onClick,
        modifier = Modifier.snowCap(snow).size(width = 237.dp, height = 81.dp),
        shape = RoundedCornerShape(12.dp),
        color = C.Card,
        focusScale = 1.1f,
    ) { lit ->
        val ink = if (lit) C.OnAccent else C.Text
        Row(Modifier.fillMaxSize().padding(horizontal = 26.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, tint = ink, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(14.dp))
            }
            Column {
                Text(title, color = ink, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(sub, color = if (lit) C.OnAccent else C.Text.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** An unfinished video: its page, how far it got and how much is left, with a progress bar. */
@Composable
private fun WatchCard(entry: WatchEntry, snow: Boolean, onClick: () -> Unit) {
    AccentBox(
        onClick = onClick,
        modifier = Modifier.snowCap(snow).size(width = 237.dp, height = 81.dp),
        shape = RoundedCornerShape(12.dp),
        color = C.Card,
        focusScale = 1.1f,
    ) { lit ->
        val ink = if (lit) C.OnAccent else C.Text
        Box(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize().padding(start = 22.dp, end = 22.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.PlayArrow, null, tint = if (lit) C.OnAccent else C.Accent, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    entry.title.ifBlank { hostOf(entry.url) },
                    color = ink, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                val left = ((entry.duration - entry.position) / 60).toInt().coerceAtLeast(1)
                Text(
                    stringResource(R.string.home_minutes_left, clockText(entry.position), left),
                    color = if (lit) C.OnAccent else C.Text.copy(alpha = 0.6f), fontSize = 12.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // How far it got.
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(4.dp)
                .background(ink.copy(alpha = 0.15f)),
        )
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(entry.fraction)
                .height(4.dp)
                .background(if (lit) C.OnAccent else C.Accent),
        )
        }
    }
}

/**
 * Looks like a text field; OK opens the address editor with history/likes suggestions,
 * the same one as the address bar on a page.
 */
@Composable
private fun SearchBar(app: HoltApp, modifier: Modifier) {
    FillBox(
        onClick = { app.nav.searchFromHome() },
        modifier = modifier.fillMaxWidth().height(48.dp),
        color = C.Card,
        focusScale = 1.028f,
    ) { focused ->
        Row(
            Modifier.fillMaxSize().padding(horizontal = 17.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // In an incognito tab the search opens there too: say so.
            val incognito = app.browser.incognito
            Icon(if (incognito) HoltIcons.Incognito else Icons.Filled.Search, null, tint = C.content(focused), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(13.dp))
            val search = stringResource(R.string.home_search_hint, app.settings.engineName ?: stringResource(R.string.search_custom_name))
            Text(
                if (incognito) stringResource(R.string.home_incognito_search, search) else search,
                color = C.content(focused),
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Clock() {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(15_000)
        }
    }
    Text(SimpleDateFormat("HH:mm", Locale.ENGLISH).format(now), color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
}
