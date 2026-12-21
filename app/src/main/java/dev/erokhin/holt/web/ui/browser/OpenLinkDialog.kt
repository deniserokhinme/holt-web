package dev.erokhin.holt.web.ui.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.ui.components.FocusSoon
import dev.erokhin.holt.web.ui.components.PillButton
import dev.erokhin.holt.web.ui.theme.HoltIcons
import dev.erokhin.holt.web.ui.settings.OptionRow
import dev.erokhin.holt.web.ui.theme.C

/**
 * A link from another app (Holt Drop): open it in a normal tab or incognito? "Don't ask again"
 * keeps the choice (Settings → Sites & data → Links from other apps). Back drops the link.
 */
@Composable
fun OpenLinkDialog(app: HoltApp) {
    val url = app.nav.openLink ?: return
    val first = remember(url) { FocusRequester() }
    var remember by remember(url) { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .focusProperties { onExit = { cancelFocusChange() } }
                .focusGroup()
                .width(440.dp)
                .shadow(24.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(C.Panel)
                .border(1.dp, C.Border, RoundedCornerShape(20.dp))
                .padding(horizontal = 24.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(stringResource(R.string.open_link_title), color = C.Text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text(url, color = C.Muted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(
                    stringResource(R.string.open_link_normal),
                    onClick = { app.answerOpenLink(incognito = false, remember = remember) },
                    modifier = Modifier.weight(1f).focusRequester(first),
                    icon = HoltIcons.Tabs,
                    primary = true,
                    large = true,
                )
                PillButton(
                    stringResource(R.string.open_link_incognito),
                    onClick = { app.answerOpenLink(incognito = true, remember = remember) },
                    modifier = Modifier.weight(1f),
                    icon = HoltIcons.Incognito,
                    large = true,
                )
            }
            Spacer(Modifier.height(10.dp))
            OptionRow(stringResource(R.string.open_link_dont_ask), stringResource(R.string.open_link_dont_ask_note), selected = remember) { remember = !remember }
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.open_link_hint), color = C.Muted, fontSize = 10.sp)
        }
    }
    FocusSoon(first)
}
