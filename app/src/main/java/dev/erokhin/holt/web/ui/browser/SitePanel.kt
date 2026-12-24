package dev.erokhin.holt.web.ui.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.state.Overlay
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*
import dev.erokhin.holt.web.util.hostOf

@Composable
fun SitePanel(app: HoltApp) {
    val host = hostOf(app.browser.url)
    val secure = app.browser.url.startsWith("https://")
    val first = remember { FocusRequester() }
    var confirm by remember { mutableStateOf(false) }
    val noPage = stringResource(R.string.site_no_page)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f))) {
        Column(
            Modifier
                .padding(start = 110.dp, top = 50.dp)
                .width(360.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(C.Panel)
                .border(1.dp, C.Border, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (secure) Icons.Filled.Lock else HoltIcons.Shield, null, tint = if (secure) C.Green else C.Red, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(host.removePrefix("www.").ifBlank { noPage }, color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Text(stringResource(if (secure) R.string.site_secure else R.string.site_not_secure), color = C.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            // Focus starts on the row below: signing out takes a step up and two presses, and leaving
            // this row takes the question back.
            PanelRow(
                if (confirm) stringResource(R.string.site_confirm_clear, host.removePrefix("www.")) else stringResource(R.string.site_clear_cookies),
                HoltIcons.Cookie,
                Modifier.onFocusChanged { if (!it.hasFocus) confirm = false },
            ) {
                if (confirm) {
                    app.browser.clearSiteCookies(host)
                    app.nav.overlay = Overlay.NONE
                } else confirm = true
            }
            PanelRow(stringResource(if (app.browser.tabDesktop) R.string.menu_request_mobile else R.string.menu_request_desktop), HoltIcons.Phone, Modifier.focusRequester(first)) {
                app.browser.toggleTabDesktop()
            }
            // For sites that turn Firefox away or serve it less (see SiteAgents).
            PanelRow(stringResource(if (app.browser.tabChrome) R.string.site_agent_firefox else R.string.site_agent_chrome), HoltIcons.Globe) {
                app.browser.toggleTabChrome()
            }
            // The site has a zoom of its own (Menu → Zoom): back to the default one (Settings → Appearance).
            if (app.browser.hasPage && app.page.pageZoom != app.settings.defaultZoom) {
                // The icon says which way the page goes.
                val icon = if (app.page.pageZoom > app.settings.defaultZoom) HoltIcons.ZoomOut else HoltIcons.ZoomIn
                PanelRow(stringResource(R.string.site_default_zoom, Math.round(app.settings.defaultZoom * 100)), icon) {
                    app.page.changeZoom(0f)
                    app.nav.overlay = Overlay.NONE
                }
            }
            PanelRow(stringResource(R.string.site_copy_address), HoltIcons.Copy) { app.page.copyText(app.browser.url, R.string.context_menu_address_copied); app.nav.overlay = Overlay.NONE }
            PanelRow(stringResource(R.string.context_menu_open_on_phone), HoltIcons.Phone) { app.nav.overlay = Overlay.NONE; app.nav.showQr(app.browser.url) }
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.common_back_closes), color = C.Muted, fontSize = 12.sp)
        }
    }
    FocusSoon(first)
}
