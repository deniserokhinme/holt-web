package dev.erokhin.holt.web.ui.browser

import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import dev.erokhin.holt.web.i18n.texts
import dev.erokhin.holt.web.i18n.with
import dev.erokhin.holt.web.state.Overlay
import dev.erokhin.holt.web.state.Screen
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*
import dev.erokhin.holt.web.util.hostOf

/** Menu drawer on the left, over the page. */
@Composable
fun MenuDrawer(app: HoltApp) {
    val first = remember { FocusRequester() }
    val s = texts().menu
    val bar = texts().bar
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f))) {
        Column(
            Modifier
                .fillMaxHeight()
                .width(300.dp)
                .closesTowards(FocusDirection.Right) { app.nav.close(Overlay.MENU) }
                .background(C.Panel)
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                Text(hostOf(app.browser.url).removePrefix("www."), color = C.Muted, fontSize = 9.sp)
                Text(app.browser.title, color = C.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                // Focus starts on Back, or on Reload when there's nowhere to go back to (a
                // disabled button can't take focus, and the menu would be left without any).
                val backFirst = app.browser.canGoBack
                MenuAction(bar.back, Icons.AutoMirrored.Filled.ArrowBack, app.browser.canGoBack, Modifier.weight(1f).then(if (backFirst) Modifier.focusRequester(first) else Modifier)) {
                    app.browser.goBack(); app.nav.overlay = Overlay.NONE
                }
                MenuAction(bar.forward, Icons.AutoMirrored.Filled.ArrowForward, app.browser.canGoForward, Modifier.weight(1f)) {
                    app.browser.goForward(); app.nav.overlay = Overlay.NONE
                }
                MenuAction(bar.reload, Icons.Filled.Refresh, true, Modifier.weight(1f).then(if (backFirst) Modifier else Modifier.focusRequester(first))) {
                    app.browser.reload(); app.nav.overlay = Overlay.NONE
                }
                MenuAction(
                    if (app.browser.liked) s.liked else bar.like,
                    if (app.browser.liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    app.browser.hasPage,
                    Modifier.weight(1f),
                    tint = if (app.browser.liked) C.Accent else C.Text,
                ) { app.browser.toggleLike() }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                MenuAction(s.zoomOut, HoltIcons.Lines, app.browser.hasPage, Modifier.weight(1f)) { app.page.changeZoom(-0.1f) }
                MenuAction("${(app.page.pageZoom * 100).toInt()}%", Icons.Filled.Refresh, app.browser.hasPage && app.page.pageZoom != 1f, Modifier.weight(1f)) { app.page.changeZoom(0f) }
                MenuAction(s.zoomIn, HoltIcons.Lines, app.browser.hasPage, Modifier.weight(1f)) { app.page.changeZoom(0.1f) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                // The page plays a video another app can open (VLC, MX Player, Kodi, …).
                app.player.video?.let { video ->
                    MenuRow(app.player.label(video), Icons.Filled.PlayArrow) {
                        app.nav.overlay = Overlay.NONE
                        app.player.play()
                    }
                }
                // The remote plays, pauses and seeks the video without full screen (e.g. to skip an ad).
                if (app.engine.current.hasVideo || app.video.pageMode) {
                    MenuRow(if (app.video.pageMode) s.videoControlsOff else s.videoControls, Icons.Filled.PlayArrow) {
                        app.nav.overlay = Overlay.NONE
                        app.video.toggle()
                    }
                }
                MenuRow(if (app.browser.tabDesktop) s.requestMobile else s.requestDesktop, HoltIcons.Phone) { app.browser.toggleTabDesktop() }
                MenuRow(bar.home, Icons.Filled.Home) { app.nav.show(Screen.HOME) }
                MenuRow(s.tabs.with("n" to app.browser.tabs.size), HoltIcons.Tabs) { app.browser.showTabs() }
                MenuRow(s.newTab, HoltIcons.Tabs) { app.browser.newTab() }
                MenuRow(s.newIncognitoTab, HoltIcons.Incognito) { app.browser.newIncognitoTab() }
                MenuRow(s.editAddress, Icons.Filled.Search) { app.nav.editAddress() }
                MenuRow(s.siteInfo, HoltIcons.Cookie) { app.nav.overlay = Overlay.SITE }
                MenuRow(bar.history, HoltIcons.Clock) { app.nav.showHistory() }
                MenuRow(s.likes, Icons.Filled.Favorite) { app.nav.showHistory(likesOnly = true) }
                MenuRow(s.addons, HoltIcons.Puzzle) { app.nav.showSettings("addons") }
                MenuRow(s.getAddons, HoltIcons.Puzzle) { app.addons.openStore() }

                MenuRow(s.settings, Icons.Filled.Settings) { app.nav.showSettings() }
            }
            Text(s.closes, color = C.Muted, fontSize = 10.sp)
        }
    }
    FocusSoon(first)
}

@Composable
private fun MenuAction(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    modifier: Modifier,
    tint: Color = C.Text,
    onClick: () -> Unit,
) {
    FocusBox(onClick = onClick, modifier = modifier.height(52.dp), shape = RoundedCornerShape(10.dp), color = C.Surface2, focusedColor = C.Surface3, enabled = enabled) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, null, tint = if (enabled) tint else C.Disabled, modifier = Modifier.size(15.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, color = if (enabled) C.Text else C.Disabled, fontSize = 9.sp)
        }
    }
}

@Composable
private fun MenuRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    FocusBox(onClick = onClick, modifier = Modifier.fillMaxWidth().height(36.dp), shape = RoundedCornerShape(9.dp), color = Color.Transparent, focusedColor = C.Surface2, grow = false) {
        Row(Modifier.fillMaxSize().padding(horizontal = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = C.Text2, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(9.dp))
            Text(label, color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
