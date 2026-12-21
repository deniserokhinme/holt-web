package dev.erokhin.holt.web.ui.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*

/**
 * Long press on the page (hold OK): actions for the link, image or selected text under the cursor,
 * plus Paste when the field under the cursor accepts it.
 */
@Composable
fun ContextMenu(app: HoltApp) {
    val el = app.page.contextElement
    val first = remember { FocusRequester() }
    val link = el?.linkUri?.takeIf { it.isNotBlank() }
    val image = el?.srcUri?.takeIf { it.isNotBlank() && el.type == org.mozilla.geckoview.GeckoSession.ContentDelegate.ContextElement.TYPE_IMAGE }
    // A video under the cursor: its own address if it has one (not blob:), else what the page played.
    val onVideo = el?.type == org.mozilla.geckoview.GeckoSession.ContentDelegate.ContextElement.TYPE_VIDEO
    val videoSrc = el?.srcUri?.takeIf { onVideo && it.startsWith("http") }
    val video = videoSrc ?: app.player.video?.url?.takeIf { onVideo }
    val selected = app.page.selectedText
    val canPaste = app.page.canPaste
    val s = texts().contextMenu

    fun done(block: () -> Unit) {
        block()
        app.page.closeMenu()
    }

    val heading = when {
        link != null -> (el.linkText?.takeIf { it.isNotBlank() } ?: el.title?.takeIf { it.isNotBlank() } ?: link)
        image != null -> el.altText?.takeIf { it.isNotBlank() } ?: s.image
        onVideo -> s.video
        selected != null -> "\u201C" + selected.take(80) + "\u201D"
        else -> s.textField
    }
    val sub = link ?: image ?: video

    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .width(380.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(C.Panel)
                .border(1.dp, C.Border, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(heading, color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, color = C.Muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))

            val rows = buildList<Triple<String, ImageVector, () -> Unit>> {
                if (onVideo && !app.video.pageMode) add(Triple(s.videoControls, Icons.Filled.PlayArrow) { done { app.video.toggle() } })
                if (video != null) add(Triple(s.playElsewhere, Icons.Filled.PlayArrow) { done { app.player.play(url = videoSrc) } })
                if (canPaste) add(Triple(s.paste, HoltIcons.Paste) { done { app.page.pasteIntoPage() } })
                if (selected != null) add(Triple(s.copyText, HoltIcons.Copy) { done { app.page.copyText(selected) } })
                if (selected != null && link == null) add(Triple(s.searchFor, Icons.Filled.Search) { done { app.browser.open(selected.trim()) } })
                if (link != null) {
                    add(Triple(s.openLink, HoltIcons.Link) { done { app.browser.open(link) } })
                    add(Triple(s.openInNewTab, HoltIcons.Tabs) { done { app.browser.openInNewTab(link) } })
                    add(Triple(s.copyLink, HoltIcons.Copy) { done { app.page.copyText(link) { contextMenu.linkCopied } } })
                    el.linkText?.takeIf { it.isNotBlank() }?.let { lt -> add(Triple(s.copyLinkText, HoltIcons.Copy) { done { app.page.copyText(lt) } }) }
                    add(Triple(s.likeLink, Icons.Filled.FavoriteBorder) { done { app.library.likeLink(link, el.linkText ?: el.title ?: "") } })
                    add(Triple(s.openOnPhone, HoltIcons.Phone) { done { app.nav.showQr(link) } })
                }
                if (image != null) {
                    add(Triple(s.openImage, HoltIcons.Image) { done { app.browser.open(image) } })
                    add(Triple(s.copyImageAddress, HoltIcons.Copy) { done { app.page.copyText(image) { contextMenu.imageAddressCopied } } })
                    add(Triple(s.useAsBackground, HoltIcons.Palette) { done { app.settings.useImageAsWallpaper(image) } })
                }
                if (video != null) add(Triple(s.copyVideoAddress, HoltIcons.Copy) { done { app.page.copyText(video) { contextMenu.videoAddressCopied } } })
                if (link == null && image == null && selected == null && !canPaste) {
                    add(Triple(s.copyPageAddress, HoltIcons.Copy) { done { app.page.copyText(app.browser.url) { contextMenu.addressCopied } } })
                }
            }
            rows.forEachIndexed { i, (label, icon, action) ->
                ContextRow(label, icon, if (i == 0) Modifier.focusRequester(first) else Modifier, action)
            }
            Spacer(Modifier.height(6.dp))
            Text(texts().common.backCloses, color = C.Muted, fontSize = 9.sp)
        }
    }
    FocusSoon(first)
}

@Composable
private fun ContextRow(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    FocusBox(onClick = onClick, modifier = modifier.fillMaxWidth().height(36.dp), shape = RoundedCornerShape(9.dp), color = Color.Transparent, focusedColor = C.Surface2, grow = false) {
        Row(Modifier.fillMaxSize().padding(horizontal = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = C.Text2, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(10.dp))
            Text(label, color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

