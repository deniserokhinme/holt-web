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
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.i18n.resources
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
    val res = resources()
    fun t(id: Int) = res.getString(id)

    fun done(block: () -> Unit) {
        block()
        app.page.closeMenu()
    }

    val heading = when {
        link != null -> (el.linkText?.takeIf { it.isNotBlank() } ?: el.title?.takeIf { it.isNotBlank() } ?: link)
        image != null -> el.altText?.takeIf { it.isNotBlank() } ?: t(R.string.context_menu_image)
        onVideo -> t(R.string.context_menu_video)
        selected != null -> "\u201C" + selected.take(80) + "\u201D"
        else -> t(R.string.context_menu_text_field)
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
                if (onVideo && !app.video.pageMode) add(Triple(t(R.string.context_menu_video_controls), Icons.Filled.PlayArrow) { done { app.modes.enter(dev.erokhin.holt.web.state.Mode.VIDEO) } })
                if (video != null) add(Triple(t(R.string.context_menu_play_elsewhere), Icons.Filled.PlayArrow) { done { app.player.play(url = videoSrc) } })
                if (canPaste) add(Triple(t(R.string.context_menu_paste), HoltIcons.Paste) { done { app.page.pasteIntoPage() } })
                if (selected != null) add(Triple(t(R.string.context_menu_copy_text), HoltIcons.Copy) { done { app.page.copyText(selected) } })
                if (selected != null && link == null) add(Triple(t(R.string.context_menu_search_for), Icons.Filled.Search) { done { app.browser.open(selected.trim()) } })
                if (link != null) {
                    add(Triple(t(R.string.context_menu_open_link), HoltIcons.Link) { done { app.browser.open(link) } })
                    add(Triple(t(R.string.context_menu_open_in_new_tab), HoltIcons.Tabs) { done { app.browser.openInNewTab(link) } })
                    add(Triple(t(R.string.context_menu_copy_link), HoltIcons.Copy) { done { app.page.copyText(link, R.string.context_menu_link_copied) } })
                    el.linkText?.takeIf { it.isNotBlank() }?.let { lt -> add(Triple(t(R.string.context_menu_copy_link_text), HoltIcons.Copy) { done { app.page.copyText(lt) } }) }
                    add(Triple(t(R.string.context_menu_like_link), Icons.Filled.FavoriteBorder) { done { app.library.likeLink(link, el.linkText ?: el.title ?: "") } })
                    if (link.startsWith("http")) add(Triple(t(R.string.context_menu_download_link), HoltIcons.Download) { done { app.downloads.download(link, app.browser.url, app.browser.incognito) } })
                    add(Triple(t(R.string.context_menu_open_on_phone), HoltIcons.Phone) { done { app.nav.showQr(link) } })
                }
                if (image != null) {
                    add(Triple(t(R.string.context_menu_open_image), HoltIcons.Image) { done { app.browser.open(image) } })
                    add(Triple(t(R.string.context_menu_copy_image_address), HoltIcons.Copy) { done { app.page.copyText(image, R.string.context_menu_image_address_copied) } })
                    add(Triple(t(R.string.context_menu_use_as_background), HoltIcons.Palette) { done { app.settings.useImageAsWallpaper(image) } })
                    if (image.startsWith("http")) add(Triple(t(R.string.context_menu_save_image), HoltIcons.Download) { done { app.downloads.download(image, app.browser.url, app.browser.incognito) } })
                }
                if (video != null) add(Triple(t(R.string.context_menu_copy_video_address), HoltIcons.Copy) { done { app.page.copyText(video, R.string.context_menu_video_address_copied) } })
                if (link == null && image == null && selected == null && !canPaste) {
                    add(Triple(t(R.string.context_menu_copy_page_address), HoltIcons.Copy) { done { app.page.copyText(app.browser.url, R.string.context_menu_address_copied) } })
                }
            }
            rows.forEachIndexed { i, (label, icon, action) ->
                ContextRow(label, icon, if (i == 0) Modifier.focusRequester(first) else Modifier, action)
            }
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.common_back_closes), color = C.Muted, fontSize = 9.sp)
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

