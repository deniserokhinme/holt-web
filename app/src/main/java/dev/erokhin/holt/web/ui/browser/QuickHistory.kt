package dev.erokhin.holt.web.ui.browser

import androidx.compose.foundation.background
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.i18n.resources
import dev.erokhin.holt.web.state.Overlay
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*
import dev.erokhin.holt.web.util.hostOf

/** Quick history & likes panel on the right, over the page. */
@Composable
fun QuickHistoryPanel(app: HoltApp) {
    val version = app.library.version
    val items = remember(version, app.nav.quickShowsLikes) {
        if (app.nav.quickShowsLikes) app.library.likes().take(7) else app.library.recent(7)
    }
    val first = remember { FocusRequester() }
    val tab = remember { FocusRequester() }
    val res = resources()
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))) {
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(340.dp)
                .closesTowards(FocusDirection.Left) { app.nav.close(Overlay.QUICK) }
                .background(C.Panel)
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ▲ from the list lands on the open tab, not on whichever is nearer (that one would
            // open, since a tab opens as the focus moves onto it).
            Row(Modifier.fillMaxWidth().focusRestorer(tab), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val likes = app.nav.quickShowsLikes
                Segment(stringResource(R.string.quick_history), HoltIcons.Clock, !likes, Modifier.weight(1f).then(if (!likes) Modifier.focusRequester(tab) else Modifier)) { app.nav.quickShowsLikes = false }
                Segment(stringResource(R.string.quick_likes), Icons.Filled.Favorite, likes, Modifier.weight(1f).then(if (likes) Modifier.focusRequester(tab) else Modifier)) { app.nav.quickShowsLikes = true }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (items.isEmpty()) {
                    Text(stringResource(if (app.nav.quickShowsLikes) R.string.quick_no_likes else R.string.quick_empty), color = C.Muted, fontSize = 14.sp, modifier = Modifier.padding(10.dp))
                }
                items.forEachIndexed { i, entry ->
                    val current = entry.url == app.browser.url
                    AccentBox(
                        onClick = { app.browser.open(entry.url) },
                        modifier = (if (i == 0) Modifier.focusRequester(first) else Modifier).fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(10.dp),
                        // The open page is grey, like the chosen item elsewhere.
                        active = current,
                        focusScale = 1.02f,
                    ) { lit ->
                        Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Monogram(entry.url, 24.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(entry.title, color = if (lit) C.OnAccent else C.Text, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (current) stringResource(R.string.quick_open_now) else "${hostOf(entry.url).removePrefix("www.")} · ${timeLabel(entry.time, res)}",
                                    color = if (lit) C.OnAccent else C.Muted, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            AccentBox(
                onClick = { app.nav.showHistory(likesOnly = app.nav.quickShowsLikes) },
                modifier = Modifier.fillMaxWidth().height(40.dp),
                shape = RoundedCornerShape(10.dp),
                color = C.Surface2,
                focusScale = 1.02f,
            ) { lit ->
                val tint = if (lit) C.OnAccent else C.Text
                Row(Modifier.fillMaxSize().padding(horizontal = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(if (app.nav.quickShowsLikes) R.string.quick_all_likes else R.string.quick_all_history), color = tint, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = tint, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.quick_closes), color = C.Muted, fontSize = 12.sp)
        }
    }
    // On opening: the first page, or the tabs when there's none. Not again when the tab changes:
    // the tab changes as the focus moves along the tabs, and the focus stays there.
    FocusSoon(if (items.isEmpty()) tab else first)
}

@Composable
private fun Segment(label: String, icon: ImageVector, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    // A tab is chosen as soon as the focus is on it (no OK needed), so the focused one is
    // always the chosen one. Out of focus the chosen one is grey, like a section in Settings.
    AccentBox(
        onClick = onClick,
        modifier = modifier.height(36.dp).onFocusChanged { if (it.isFocused && !active) onClick() },
        shape = RoundedCornerShape(7.dp),
        active = active,
        focusScale = 1f,
    ) { lit ->
        val tint = when {
            lit -> C.OnAccent
            active -> C.Text
            else -> C.Text2
        }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = tint, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}
