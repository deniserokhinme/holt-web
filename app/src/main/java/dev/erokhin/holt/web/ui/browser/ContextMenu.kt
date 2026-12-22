package dev.erokhin.holt.web.ui.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
import dev.erokhin.holt.web.state.Mode
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*

/**
 * Long press on the page (hold OK): actions for the link, image or selected text under the cursor,
 * plus Paste when the field under the cursor accepts it; anywhere else, the page's own. At the
 * bottom, the modes (scroll, select text, zoom, video controls).
 */
@Composable
fun ContextMenu(app: HoltApp) {
    val el = app.page.contextElement
    val first = remember { FocusRequester() }
    val last = remember { FocusRequester() }
    val link = el?.linkUri?.takeIf { it.isNotBlank() }
    val image = el?.srcUri?.takeIf { it.isNotBlank() && el.type == org.mozilla.geckoview.GeckoSession.ContentDelegate.ContextElement.TYPE_IMAGE }
    // A video under the cursor: its own address if it has one (not blob:), else what the page played.
    val onVideo = el?.type == org.mozilla.geckoview.GeckoSession.ContentDelegate.ContextElement.TYPE_VIDEO
    val videoSrc = el?.srcUri?.takeIf { onVideo && it.startsWith("http") }
    val video = videoSrc ?: app.player.video?.url?.takeIf { onVideo }
    val selected = app.page.selectedText
    val canPaste = app.page.canPaste
    // Nothing in particular under the cursor: the page itself.
    val onPage = link == null && image == null && !onVideo && selected == null && !canPaste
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
        canPaste -> t(R.string.context_menu_text_field)
        else -> app.engine.current.title.ifBlank { t(R.string.context_menu_page) }
    }
    val sub = link ?: image ?: video ?: app.browser.url.takeIf { onPage }

    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .padding(vertical = 12.dp)
                .width(380.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(C.Panel)
                .border(1.dp, C.Border, RoundedCornerShape(16.dp))
                // A link on an image has many rows: taller than the screen, it scrolls with the focus.
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(heading, color = C.Text, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, color = C.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))

            val rows = buildList<Triple<String, ImageVector, () -> Unit>> {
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
            // Round and round: ▲ on the first row goes to the last (the bottom row of modes),
            // ▼ on the bottom row back to the first.
            rows.forEachIndexed { i, (label, icon, action) ->
                ContextRow(label, icon, if (i == 0) Modifier.focusRequester(first).onArrow(Key.DirectionUp, last) else Modifier, action)
            }

            // The modes, in one row: the menu closes, then the mode goes on (Select text starts
            // at the cursor, which needs the page back).
            val modes = buildList {
                add(Triple(Mode.SCROLL, t(R.string.context_menu_mode_scroll), HoltIcons.Scroll))
                add(Triple(Mode.SELECT, t(R.string.context_menu_mode_select), HoltIcons.TextCursor))
                add(Triple(Mode.ZOOM, t(R.string.context_menu_mode_zoom), HoltIcons.ZoomIn))
                if (app.engine.current.hasVideo) add(Triple(Mode.VIDEO, t(R.string.context_menu_mode_video), Icons.Filled.PlayArrow))
            }
            Spacer(Modifier.height(6.dp))
            Text(t(R.string.context_menu_modes), color = C.Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                modes.forEachIndexed { i, (mode, label, icon) ->
                    val wrap = Modifier.onArrow(Key.DirectionDown, first)
                    ModeChip(label, icon, Modifier.weight(1f).then(if (i == modes.lastIndex) wrap.focusRequester(last) else wrap)) {
                        app.page.closeMenu()
                        app.modes.enter(mode)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.common_back_closes), color = C.Muted, fontSize = 12.sp)
        }
    }
    // Again when what's in it changes (the page's answer came after its own menu opened), so
    // the focus doesn't stay on a row that now does something else.
    FocusSoon(first, key = Triple(el, selected, canPaste))
}

/** [arrow] pressed here moves the focus to [to] instead (the menu goes round). */
private fun Modifier.onArrow(arrow: Key, to: FocusRequester): Modifier = onPreviewKeyEvent { e ->
    if (e.key != arrow) return@onPreviewKeyEvent false
    if (e.type == KeyEventType.KeyDown) runCatching { to.requestFocus() }
    true
}

/** A mode at the bottom of the menu: its icon over its name. */
@Composable
private fun ModeChip(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    AccentBox(onClick = onClick, modifier = modifier.height(60.dp), shape = RoundedCornerShape(9.dp), color = C.Surface) { lit ->
        Column(
            Modifier.fillMaxSize().padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, null, tint = if (lit) C.OnAccent else C.Text2, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(4.dp))
            // A long name (Video controls, Sterowanie wideo) takes a second line.
            Text(
                label, color = if (lit) C.OnAccent else C.Text, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ContextRow(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    // A wide row grows less.
    AccentBox(onClick = onClick, modifier = modifier.fillMaxWidth().height(44.dp), shape = RoundedCornerShape(9.dp), focusScale = 1.02f) { lit ->
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = if (lit) C.OnAccent else C.Text2, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, color = if (lit) C.OnAccent else C.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

