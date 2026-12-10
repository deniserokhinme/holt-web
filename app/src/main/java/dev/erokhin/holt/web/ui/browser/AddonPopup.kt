package dev.erokhin.holt.web.ui.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.ui.theme.*

/** An add-on popup (e.g. the uBlock panel) in the top right corner. The cursor works inside it. */
@Composable
fun AddonPopupPanel(app: HoltApp) {
    val popup = app.addons.popup ?: return
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))) {
        Column(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 50.dp, end = 16.dp)
                .width(380.dp)
                .height(440.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(C.Panel)
                .border(1.dp, C.Border, RoundedCornerShape(14.dp)),
        ) {
            Row(
                Modifier.fillMaxWidth().height(34.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(popup.ext.metaData.name ?: popup.ext.id, color = C.Text, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
                Text("Back closes", color = C.Muted, fontSize = 9.sp)
            }
            androidx.compose.ui.viewinterop.AndroidView(
                factory = { ctx ->
                    org.mozilla.geckoview.GeckoView(ctx).apply {
                        setSession(popup.session)
                        app.addons.popupView = this
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { app.addons.popupRect = it.boundsInRoot() },
            )
        }
    }
}
