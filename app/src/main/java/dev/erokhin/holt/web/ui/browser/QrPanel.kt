package dev.erokhin.holt.web.ui.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*

/** A link as a QR code, to continue on the phone. */
@Composable
fun LinkQrPanel(app: HoltApp) {
    val text = app.nav.qr?.text ?: return
    val qr = remember(text) { qrBitmap(text) }
    val close = remember { FocusRequester() }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(C.Panel)
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(app.nav.qr?.title ?: stringResource(R.string.qr_title), color = C.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            app.nav.qr?.note?.let { Text(it, color = C.Text2, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.width(300.dp)) }
            androidx.compose.foundation.Image(
                qr, null,
                Modifier.size(220.dp).clip(RoundedCornerShape(10.dp)).background(Color.White).padding(10.dp),
            )
            Text(text, color = C.Muted, fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(260.dp))
            PillButton(stringResource(R.string.common_close), onClick = { app.nav.qr = null }, modifier = Modifier.focusRequester(close))
        }
    }
    FocusSoon(close)
}
