package dev.erokhin.holt.web.ui.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.ui.theme.*

/** Height of the header with the add-on's name. */
private val HEADER = 40.dp

/**
 * Add-on popups are made for desktop Firefox, up to 600 px tall, and some can't scroll themselves
 * (NordVPN's has `overflow: hidden`): on a TV, lower than that, their bottom would be cut off.
 */
private val MIN_POPUP_HEIGHT = 600.dp

/**
 * An add-on popup (e.g. the uBlock panel) over the whole screen: in a small corner window popups
 * like Bitwarden's are cramped and hard to read from the couch. The cursor works inside it; when
 * the screen is lower than the popup, the popup scrolls as a whole (see [MIN_POPUP_HEIGHT]).
 */
@Composable
fun AddonPopupPanel(app: HoltApp) {
    val popup = app.addons.popup ?: return
    key(popup) {
        val scroll = rememberScrollState()
        DisposableEffect(scroll) {
            app.addons.popupScroller = { dy -> scroll.dispatchRawDelta(dy) }
            onDispose { app.addons.popupScroller = null }
        }
        Box(Modifier.fillMaxSize().background(C.Bg)) {
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .padding(top = HEADER)
                    .onGloballyPositioned { app.addons.popupArea = it.boundsInRoot() },
            ) {
                val height = maxOf(maxHeight, MIN_POPUP_HEIGHT)
                // Only scrolled by the remote (the cursor at the edges, page buttons).
                Box(Modifier.fillMaxSize().verticalScroll(scroll, enabled = false)) {
                    androidx.compose.ui.viewinterop.AndroidView(
                        factory = { ctx ->
                            org.mozilla.geckoview.GeckoView(ctx).apply {
                                setSession(popup.session)
                                app.addons.popupView = this
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(height)
                            // Where the whole view is, even the part scrolled out of sight.
                            .onGloballyPositioned { app.addons.popupRect = Rect(it.positionInRoot(), it.size.toSize()) },
                    )
                }
            }
            // Drawn last: the scrolled web view stays under it.
            Row(
                Modifier.fillMaxWidth().height(HEADER).background(C.Panel).padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(popup.ext.metaData.name ?: popup.ext.id, color = C.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
                Text(androidx.compose.ui.res.stringResource(dev.erokhin.holt.web.R.string.browser_back_closes), color = C.Muted, fontSize = 11.sp)
            }
        }
    }
}
