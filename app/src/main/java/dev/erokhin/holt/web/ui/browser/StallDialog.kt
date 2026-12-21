package dev.erokhin.holt.web.ui.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.i18n.texts
import dev.erokhin.holt.web.i18n.with
import dev.erokhin.holt.web.ui.components.FocusSoon
import dev.erokhin.holt.web.ui.components.PillButton
import dev.erokhin.holt.web.ui.theme.C
import dev.erokhin.holt.web.ui.theme.HoltIcons
import dev.erokhin.holt.web.util.hostOf

/**
 * The page on screen looks frozen. Wait gives it more time (the question comes back if it is
 * still stuck later); Refresh loads it again in a fresh process; Go home closes it. Back means Wait.
 */
@Composable
fun StallDialog(app: HoltApp) {
    val stall = app.engine.stall ?: return
    val wait = remember(stall) { FocusRequester() }
    val s = texts().stall
    val host = hostOf(stall.url).removePrefix("www.").ifBlank { s.thisPage }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .width(480.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(C.Panel)
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(s.title.with("site" to host), color = C.Text, fontSize = 20.sp)
            Text(
                s.text,
                color = C.Text2,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PillButton(s.wait, onClick = { app.engine.keepWaiting() }, modifier = Modifier.focusRequester(wait), icon = HoltIcons.Clock, large = true)
                PillButton(s.refresh, onClick = { app.engine.reloadStalled() }, icon = Icons.Filled.Refresh, large = true)
                PillButton(s.goHome, onClick = { app.engine.leaveStalled() }, icon = Icons.Outlined.Home, large = true)
            }
        }
    }
    FocusSoon(wait)
}
