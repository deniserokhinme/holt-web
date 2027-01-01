package dev.erokhin.holt.web.ui.browser

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.key
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.engine.Tab
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*
import dev.erokhin.holt.web.util.hostOf

@Composable
fun TabsOverlay(app: HoltApp) {
    val tabs = app.browser.tabs.toList()
    val currentId = app.browser.currentTabId
    val currentFocus = remember { FocusRequester() }
    // Each tab's card. Closing a tab takes its ✕ (which had the focus) away with it: the focus goes
    // to the card of the tab now in its place, or of the one before it when it was the last.
    val cardFocus = remember { HashMap<Int, FocusRequester>() }
    var refocus by remember { mutableStateOf<Int?>(null) }
    refocus?.let { index ->
        LaunchedEffect(index, tabs.size) {
            val target = tabs.getOrNull(index.coerceAtMost(tabs.lastIndex))
            if (target != null) {
                repeat(5) {
                    runCatching { cardFocus[target.id]?.requestFocus() }
                    delay(40)
                }
            }
            refocus = null
        }
    }
    // Cards are shaped like the page (the tab list covers it, but it's laid out underneath).
    val cardAspect = remember { app.engine.pageAspect }
    Box(Modifier.fillMaxSize().background(C.Bg).padding(top = 27.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.padding(horizontal = 58.dp).height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(HoltIcons.Tabs, null, tint = C.Text, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.tabs_title), color = C.Text, fontSize = 20.sp)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.tabs_open, tabs.size), color = C.Muted, fontSize = 14.sp)
                Spacer(Modifier.weight(1f))
                Text(stringResource(R.string.tabs_hint), color = C.Muted, fontSize = 12.sp)
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                // Room around the cards so a focused (grown) one isn't clipped.
                contentPadding = PaddingValues(horizontal = 58.dp, vertical = 14.dp),
            ) {
                itemsIndexed(tabs, key = { _, tab -> tab.id }) { index, tab ->
                    val current = tab.id == currentId
                    val cardRequester = remember { FocusRequester() }
                    DisposableEffect(tab.id) {
                        cardFocus[tab.id] = cardRequester
                        onDispose { cardFocus.remove(tab.id) }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val cardModifier = Modifier.focusRequester(cardRequester)
                        TabCard(tab, current, cardAspect, if (current) cardModifier.focusRequester(currentFocus) else cardModifier) {
                            app.browser.switchTab(tab.id)
                        }
                        IconCircle(
                            Icons.Filled.Close,
                            stringResource(R.string.tabs_close),
                            onClick = {
                                refocus = index
                                app.browser.closeTab(tab.id)
                            },
                            size = 28.dp,
                        )
                    }
                }
                item(key = "new") {
                    NewTabCard(Icons.Filled.Add, stringResource(R.string.tabs_new_tab), cardAspect) { app.browser.newTab() }
                }
                item(key = "new-incognito") {
                    NewTabCard(HoltIcons.Incognito, stringResource(R.string.tabs_new_incognito), cardAspect) { app.browser.newIncognitoTab() }
                }
            }
        }
    }
    FocusSoon(currentFocus)
}

@Composable
private fun NewTabCard(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, aspect: Float, onClick: () -> Unit) {
    AccentBox(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().aspectRatio(aspect),
        shape = RoundedCornerShape(12.dp),
        color = C.Card.copy(alpha = 0.5f),
        focusScale = 1.08f,
    ) { lit ->
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, null, tint = if (lit) C.OnAccent else C.Text, modifier = Modifier.size(26.dp))
            Spacer(Modifier.height(6.dp))
            Text(label, color = if (lit) C.OnAccent else C.Text, fontSize = 16.sp)
        }
    }
}

/** A tab: a screenshot of its page (or a monogram until there is one) with the title over a gradient. */
@Composable
private fun TabCard(tab: Tab, current: Boolean, aspect: Float, modifier: Modifier, onClick: () -> Unit) {
    val empty = !tab.hasPage
    val thumbnail = tab.thumbnail
    FocusBox(
        onClick = onClick,
        // Shaped like the page, so its screenshot fits whole.
        modifier = modifier.fillMaxWidth().aspectRatio(aspect),
        shape = RoundedCornerShape(12.dp),
        color = C.Card,
        focusedColor = C.Card,
        focusScale = 1.08f,
    ) {
        when {
            thumbnail != null && !empty -> Image(
                thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize(),
            )
            empty -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Search, null, tint = C.Muted, modifier = Modifier.size(26.dp))
            }
            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Monogram(tab.url, 40.dp)
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))),
        )
        Column(
            Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Text(
                if (empty) stringResource(R.string.tabs_new_tab) else tab.title.ifBlank { hostOf(tab.url) },
                color = Color(0xFFEFF1F6),
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!empty) {
                Text(
                    hostOf(tab.url).removePrefix("www."),
                    color = Color(0xFFEFF1F6).copy(alpha = 0.6f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (tab.incognito) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopEnd) {
                Row(
                    Modifier
                        .padding(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.75f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(HoltIcons.Incognito, null, tint = Color.White, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.tabs_incognito), color = Color.White, fontSize = 12.sp)
                }
            }
        }
        if (current) {
            Text(
                stringResource(R.string.tabs_current),
                color = C.OnAccent,
                fontSize = 12.sp,
                modifier = Modifier
                    .padding(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(C.Accent)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}
