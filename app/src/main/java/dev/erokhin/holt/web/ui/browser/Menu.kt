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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.state.Overlay
import dev.erokhin.holt.web.state.Screen
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*
import dev.erokhin.holt.web.util.hostOf

/** Menu drawer on the left, over the page. */
@Composable
fun MenuDrawer(app: HoltApp) {
    val first = remember { FocusRequester() }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f))) {
        Column(
            Modifier
                .fillMaxHeight()
                .width(320.dp)
                .closesTowards(FocusDirection.Right) { app.nav.close(Overlay.MENU) }
                .background(C.Panel)
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                Text(hostOf(app.browser.url).removePrefix("www."), color = C.Muted, fontSize = 12.sp)
                Text(app.browser.title, color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 20.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                // Focus starts on Back, or on Reload when there's nowhere to go back to (a
                // disabled button can't take focus, and the menu would be left without any).
                val backFirst = app.browser.canGoBack
                MenuAction(stringResource(R.string.bar_back), Icons.AutoMirrored.Filled.ArrowBack, app.browser.canGoBack, Modifier.weight(1f).then(if (backFirst) Modifier.focusRequester(first) else Modifier)) {
                    app.browser.goBack(); app.nav.overlay = Overlay.NONE
                }
                MenuAction(stringResource(R.string.bar_forward), Icons.AutoMirrored.Filled.ArrowForward, app.browser.canGoForward, Modifier.weight(1f)) {
                    app.browser.goForward(); app.nav.overlay = Overlay.NONE
                }
                MenuAction(stringResource(R.string.bar_reload), Icons.Filled.Refresh, true, Modifier.weight(1f).then(if (backFirst) Modifier else Modifier.focusRequester(first))) {
                    app.browser.reload(); app.nav.overlay = Overlay.NONE
                }
                MenuAction(
                    stringResource(if (app.browser.liked) R.string.menu_liked else R.string.bar_like),
                    if (app.browser.liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    app.browser.hasPage,
                    Modifier.weight(1f),
                    tint = if (app.browser.liked) C.Accent else C.Text,
                ) { app.browser.toggleLike() }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                MenuAction(stringResource(R.string.menu_zoom_out), HoltIcons.ZoomOut, app.browser.hasPage, Modifier.weight(1f)) { app.page.changeZoom(-0.1f) }
                // Back to the default zoom (Settings → Appearance), so it's offered when the page differs
                // from it. No icon: the zoom itself, big, is what it shows.
                MenuAction("${Math.round(app.page.pageZoom * 100)}%", null, app.browser.hasPage && app.page.pageZoom != app.settings.defaultZoom, Modifier.weight(1f)) { app.page.changeZoom(0f) }
                MenuAction(stringResource(R.string.menu_zoom_in), HoltIcons.ZoomIn, app.browser.hasPage, Modifier.weight(1f)) { app.page.changeZoom(0.1f) }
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
                    MenuRow(stringResource(if (app.video.pageMode) R.string.menu_video_controls_off else R.string.menu_video_controls), Icons.Filled.PlayArrow) {
                        app.nav.overlay = Overlay.NONE
                        app.modes.toggle(dev.erokhin.holt.web.state.Mode.VIDEO)
                    }
                }
                MenuRow(stringResource(if (app.browser.tabDesktop) R.string.menu_request_mobile else R.string.menu_request_desktop), HoltIcons.Phone) { app.browser.toggleTabDesktop() }
                MenuRow(stringResource(R.string.bar_home), Icons.Filled.Home) { app.nav.show(Screen.HOME) }
                MenuRow(stringResource(R.string.menu_tabs, app.browser.tabs.size), HoltIcons.Tabs) { app.browser.showTabs() }
                MenuRow(stringResource(R.string.menu_new_tab), HoltIcons.Tabs) { app.browser.newTab() }
                MenuRow(stringResource(R.string.menu_new_incognito_tab), HoltIcons.Incognito) { app.browser.newIncognitoTab() }
                MenuRow(stringResource(R.string.menu_edit_address), Icons.Filled.Search) { app.nav.editAddress() }
                MenuRow(stringResource(R.string.menu_site_info), HoltIcons.Cookie) { app.nav.overlay = Overlay.SITE }
                MenuRow(stringResource(R.string.bar_history), HoltIcons.Clock) { app.nav.showHistory() }
                MenuRow(stringResource(R.string.menu_likes), Icons.Filled.Favorite) { app.nav.showHistory(likesOnly = true) }
                MenuRow(stringResource(R.string.menu_downloads), HoltIcons.Download) { app.nav.showDownloads() }
                MenuRow(stringResource(R.string.menu_addons), HoltIcons.Puzzle) { app.nav.showSettings("addons") }
                MenuRow(stringResource(R.string.menu_get_addons), HoltIcons.Puzzle) { app.addons.openStore() }

                MenuRow(stringResource(R.string.menu_settings), Icons.Filled.Settings) { app.nav.showSettings() }
                MenuRow(stringResource(R.string.menu_exit), Icons.AutoMirrored.Filled.ExitToApp) {
                    app.nav.overlay = Overlay.NONE
                    app.exit()
                }
            }
            Text(stringResource(R.string.menu_closes), color = C.Muted, fontSize = 12.sp)
        }
    }
    FocusSoon(first)
}

@Composable
private fun MenuAction(
    label: String,
    icon: ImageVector?,
    enabled: Boolean,
    modifier: Modifier,
    tint: Color = C.Text,
    onClick: () -> Unit,
) {
    AccentBox(onClick = onClick, modifier = modifier.height(60.dp), shape = RoundedCornerShape(12.dp), color = C.Surface2, enabled = enabled) { lit ->
        Column(
            Modifier.fillMaxSize().padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val ink = if (lit) C.OnAccent else if (enabled) C.Text else C.Disabled
            if (icon != null) {
                Icon(icon, null, tint = if (lit) C.OnAccent else if (enabled) tint else C.Disabled, modifier = Modifier.size(18.dp))
                Spacer(Modifier.height(4.dp))
                // A long name takes a second line rather than being cut off.
                Text(label, color = ink, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            } else {
                Text(label, color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

@Composable
private fun MenuRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    AccentBox(onClick = onClick, modifier = Modifier.fillMaxWidth().height(44.dp), shape = RoundedCornerShape(10.dp), focusScale = 1.02f) { lit ->
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = if (lit) C.OnAccent else C.Text2, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, color = if (lit) C.OnAccent else C.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
