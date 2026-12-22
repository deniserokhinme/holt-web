package dev.erokhin.holt.web.ui.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
        if (app.nav.quickShowsLikes) app.library.likes().take(8) else app.library.recent(8)
    }
    val first = remember { FocusRequester() }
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
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(C.Surface2).padding(3.dp),
            ) {
                Segment(stringResource(R.string.quick_history), HoltIcons.Clock, !app.nav.quickShowsLikes, Modifier.weight(1f)) { app.nav.quickShowsLikes = false }
                Segment(stringResource(R.string.quick_likes), Icons.Filled.Favorite, app.nav.quickShowsLikes, Modifier.weight(1f)) { app.nav.quickShowsLikes = true }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (items.isEmpty()) {
                    Text(stringResource(if (app.nav.quickShowsLikes) R.string.quick_no_likes else R.string.quick_empty), color = C.Muted, fontSize = 11.sp, modifier = Modifier.padding(10.dp))
                }
                items.forEachIndexed { i, entry ->
                    val current = entry.url == app.browser.url
                    AccentBox(
                        onClick = { app.browser.open(entry.url) },
                        modifier = (if (i == 0) Modifier.focusRequester(first) else Modifier).fillMaxWidth().height(36.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = if (current) C.Surface else Color.Transparent,
                    ) { lit ->
                        Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Monogram(entry.url, 20.dp)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(entry.title, color = if (lit) C.OnAccent else C.Text, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (current) stringResource(R.string.quick_open_now) else "${hostOf(entry.url).removePrefix("www.")} · ${timeLabel(entry.time, res)}",
                                    color = if (lit) C.OnAccent.copy(alpha = 0.75f) else C.Muted, fontSize = 8.sp, maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
            AccentBox(
                onClick = { app.nav.showHistory(likesOnly = app.nav.quickShowsLikes) },
                modifier = Modifier.fillMaxWidth().height(32.dp).border(1.dp, C.Border, RoundedCornerShape(10.dp)),
                shape = RoundedCornerShape(10.dp),
            ) { lit ->
                val tint = if (lit) C.OnAccent else C.Text
                Row(Modifier.fillMaxSize().padding(horizontal = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(if (app.nav.quickShowsLikes) R.string.quick_all_likes else R.string.quick_all_history), color = tint, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = tint, modifier = Modifier.size(13.dp))
                }
            }
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.quick_closes), color = C.Muted, fontSize = 10.sp)
        }
    }
    FocusSoon(first, app.nav.quickShowsLikes)
}

@Composable
private fun Segment(label: String, icon: ImageVector, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    // The chosen one stays light, so it isn't mistaken for the focused one (the accent).
    AccentBox(
        onClick = onClick,
        modifier = modifier.height(28.dp),
        shape = RoundedCornerShape(7.dp),
        color = if (active) C.Text else Color.Transparent,
    ) { lit ->
        val tint = when {
            lit -> C.OnAccent
            active -> C.Bg
            else -> C.Text2
        }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(11.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, color = tint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}
