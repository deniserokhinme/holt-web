package dev.erokhin.holt.web.ui.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.res.stringResource
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.state.Overlay
import dev.erokhin.holt.web.state.Layer
import androidx.compose.runtime.mutableStateOf
import dev.erokhin.holt.web.state.Screen
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.theme.*
import dev.erokhin.holt.web.util.hostOf
import kotlinx.coroutines.delay

/** Top bar items by id: where they are and how to focus them (for entering the bar near the cursor). */
private class BarTargets {
    class Target(val rect: androidx.compose.ui.geometry.Rect, val focus: FocusRequester, val enabled: () -> Boolean)

    val all = mutableMapOf<String, Target>()

    /** The item with the focus (while the bar has it). */
    var focusedId: String? = null

    /** Middle of the focused item: going down from the bar, the cursor appears under it. */
    fun focusedX(): Float? = focusedId?.let { all[it] }?.rect?.center?.x

    /**
     * The item under [x], or the closest one. Disabled buttons (e.g. Forward with no history)
     * can't take focus, so they're skipped instead of letting focus land somewhere random.
     */
    fun nearest(x: Float): FocusRequester? =
        all.values.filter { it.enabled() }
            .minByOrNull { t ->
                when {
                    x < t.rect.left -> t.rect.left - x
                    x > t.rect.right -> x - t.rect.right
                    else -> 0f
                }
            }?.focus
}

/** ▲ in the top bar scrolls the page up by this much of its height. */
private const val BAR_UP_SCROLL = 0.3f

private val LocalBarTargets = androidx.compose.runtime.staticCompositionLocalOf { BarTargets() }

/**
 * Browser layer: top bar and page. Always composed, even under the home screen,
 * so GeckoView is never recreated.
 */
@Composable
fun BrowserLayer(app: HoltApp, onPageBounds: (androidx.compose.ui.geometry.Rect) -> Unit) {
    Column(Modifier.fillMaxSize().background(C.Bg)) {
        if (!app.browser.fullScreen) TopBar(app)
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .onGloballyPositioned { onPageBounds(it.boundsInRoot()) },
        ) {
            AndroidView(
                factory = {
                    val view = app.engine.view
                    (view.parent as? android.view.ViewGroup)?.removeView(view)
                    view
                },
                modifier = Modifier.fillMaxSize(),
            )
            if (app.browser.progress in 1..99) {
                Box(
                    Modifier
                        .fillMaxWidth(app.browser.progress / 100f)
                        .height(2.dp)
                        .background(C.Accent),
                )
            }
        }
    }
}

/**
 * Top bar. The cursor doesn't go here: ▲ at the top of the page moves the D-pad focus into the bar
 * (◀ ▶ between buttons, OK to press, ▼ or Back to return to the page).
 */
@Composable
private fun TopBar(app: HoltApp) {
    val targets = remember { BarTargets() }
    // A panel opened from the bar went (Back): its button gets the focus back.
    val barOnTop = app.nav.top == Layer.Bar
    val barOpen = app.nav.barOpen
    var covered by remember { mutableStateOf(false) }
    // The button the panel was opened from, kept as it opened: when the panel goes, Compose hands
    // the focus to the bar's first button (Reload) before this gives it back.
    var returnTo by remember { mutableStateOf<String?>(null) }
    // The bar had the keys since it opened (not opened straight under a dialog: then no button of
    // this time was focused, and the last one is from an earlier time).
    var hadKeys by remember { mutableStateOf(false) }
    LaunchedEffect(barOnTop, barOpen) {
        if (!barOpen) {
            covered = false
            hadKeys = false
            returnTo = null
            targets.focusedId = null
            return@LaunchedEffect
        }
        if (!barOnTop) {
            if (!covered) returnTo = targets.focusedId.takeIf { hadKeys }
            covered = true
            return@LaunchedEffect
        }
        hadKeys = true
        if (!covered) return@LaunchedEffect
        covered = false
        repeat(4) {
            val target = returnTo?.let { targets.all[it] }?.takeIf { it.enabled() }?.focus
                ?: targets.nearest(app.nav.barEntryX)
            if (target != null) {
                runCatching { target.requestFocus() }
                return@LaunchedEffect
            }
            delay(40)
        }
    }
    LaunchedEffect(app.nav.barFocusNonce) {
        if (!app.nav.barFocus) return@LaunchedEffect
        repeat(4) {
            val target = targets.nearest(app.nav.barEntryX)
            if (target != null) {
                runCatching { target.requestFocus() }
                return@LaunchedEffect
            }
            delay(40)
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalBarTargets provides targets) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(58.dp)
            .background(C.Bg)
            .onPreviewKeyEvent { e ->
                if (app.nav.barFocus && e.key == Key.DirectionDown) {
                    if (e.type == KeyEventType.KeyUp) {
                        targets.focusedX()?.let { app.cursor.placeBelowBar(it) }
                        app.nav.leaveTopBar()
                    }
                    true
                } else if (app.nav.barFocus && e.key == Key.DirectionUp) {
                    // ▲ went on from the page into the bar: keep scrolling the page up
                    // (a step per tap, smoothly while held).
                    app.cursor.barUp(app.input.of(e.nativeKeyEvent), e.nativeKeyEvent, BAR_UP_SCROLL)
                    true
                } else false
            }
            .padding(start = 34.dp, end = 38.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BarButton(app, "back", Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.bar_back), enabled = app.browser.canGoBack) { app.browser.goBack() }
        BarButton(app, "forward", Icons.AutoMirrored.Filled.ArrowForward, stringResource(R.string.bar_forward), enabled = app.browser.canGoForward) { app.browser.goForward() }
        BarButton(app, "reload", Icons.Filled.Refresh, stringResource(R.string.bar_reload)) { app.browser.reload() }
        BarButton(app, "home", Icons.Outlined.Home, stringResource(R.string.bar_home)) { app.nav.barFocus = false; app.nav.show(Screen.HOME) }
        Spacer(Modifier.width(10.dp))
        // Site settings: info, cookies, desktop/mobile version.
        BarButton(app, "site", HoltIcons.Tune, stringResource(R.string.bar_site_settings)) { app.nav.overlay = Overlay.SITE }
        // Address: edit in place, with suggestions.
        BarFocusable(app, "address", Modifier.weight(1f).height(32.dp), onClick = { app.nav.editAddress() }) { focused ->
            Row(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(50))
                    .background(if (focused) C.Accent else C.Field)
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (app.browser.incognito) {
                    Icon(HoltIcons.Incognito, stringResource(R.string.bar_incognito_tab), tint = if (focused) C.OnAccent else C.Text, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    displayUrl(app.browser.url),
                    color = if (focused) C.OnAccent else C.Text2,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // The page plays a video another app can open: one press hands it over.
        app.player.video?.let { video ->
            BarButton(app, "video", Icons.Filled.PlayArrow, app.player.label(video), tint = C.Accent) {
                app.nav.barFocus = false
                app.player.play()
            }
        }
        TabsButton(app)
        Spacer(Modifier.width(10.dp))
        // Pinned add-ons (uBlock by default): icon, badge, click opens the add-on's popup.
        app.addons.pinnedExtensions().forEach { ext -> AddonButton(app, ext) }
        BarButton(app, "history", HoltIcons.History, stringResource(R.string.bar_history)) { app.nav.showQuick() }
        BarButton(
            app,
            "like",
            if (app.browser.liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            stringResource(if (app.browser.liked) R.string.bar_unlike else R.string.bar_like),
        ) { app.browser.toggleLike() }
        BarButton(app, "menu", Icons.Filled.Menu, stringResource(R.string.bar_menu)) { app.nav.toggle(Overlay.MENU) }
    }
    }
}

/** The page address as shown in the bar: without the scheme and "www.". */
private fun displayUrl(url: String) =
    url.substringAfter("://", url).removePrefix("www.").removeSuffix("/")

/** Something in the top bar that the D-pad can focus and press. */
@Composable
private fun BarFocusable(
    app: HoltApp,
    id: String,
    modifier: Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable (focused: Boolean) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val focus = remember { FocusRequester() }
    val targets = LocalBarTargets.current
    // Read when entering the bar, so a button that just became enabled counts.
    val enabledNow by androidx.compose.runtime.rememberUpdatedState(enabled)
    androidx.compose.runtime.DisposableEffect(id) {
        onDispose { targets.all.remove(id) }
    }
    Box(
        modifier
            .onGloballyPositioned { coords -> targets.all[id] = BarTargets.Target(coords.boundsInRoot(), focus) { enabledNow } }
            .focusRequester(focus)
            .onFocusChanged { if (it.isFocused) targets.focusedId = id }
            // Only reachable with the D-pad while the bar has the focus (not while the cursor is on the
            // page); under a panel opened from it, it keeps its focused button for coming back (the
            // panel doesn't let the arrows out, see layerFocus).
            .focusProperties { canFocus = app.nav.barOpen }
            .clickable(interactionSource = interaction, indication = null, enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        content(focused && app.nav.barFocus)
    }
}

/** Round top bar button: 32dp; focused, it fills with the accent and grows by a quarter. */
@Composable
private fun BarCircle(focused: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .graphicsLayer {
                val s = if (focused) 1.25f else 1f
                scaleX = s
                scaleY = s
            }
            .clip(RoundedCornerShape(50))
            .background(if (focused) C.Accent else C.Control),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun TabsButton(app: HoltApp) {
    val count = app.browser.tabs.size
    BarFocusable(app, "tabs", Modifier.height(32.dp), onClick = { app.browser.showTabs() }) { focused ->
        BarCircle(focused, Modifier.fillMaxHeight().padding(horizontal = 0.dp)) {
            Row(Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(HoltIcons.Tabs, stringResource(R.string.bar_tabs), tint = C.content(focused), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("$count", color = C.content(focused), fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun AddonButton(app: HoltApp, ext: org.mozilla.geckoview.WebExtension) {
    val action = app.addons.actionFor(ext.id)
    val icon = app.addons.icons[ext.id]
    val badge = action?.badgeText?.takeIf { it.isNotBlank() }
    BarFocusable(app, "addon-" + ext.id, Modifier.size(32.dp), onClick = { app.addons.click(ext) }) { focused ->
        Box(Modifier.fillMaxSize()) {
            BarCircle(focused, Modifier.fillMaxSize()) {
                if (icon != null) {
                    androidx.compose.foundation.Image(icon, contentDescription = ext.metaData.name, modifier = Modifier.size(18.dp))
                } else {
                    Monogram(ext.metaData.homepageUrl ?: (ext.metaData.name ?: ext.id), 18.dp)
                }
            }
            if (badge != null) {
                Text(
                    badge,
                    color = C.OnAccent,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 6.dp, y = (-4).dp)
                        .clip(RoundedCornerShape(50))
                        .background(C.Accent)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
    }
}

@Composable
private fun BarButton(
    app: HoltApp,
    id: String,
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    tint: Color? = null,
    action: () -> Unit,
) {
    BarFocusable(app, id, Modifier.size(32.dp), enabled = enabled, onClick = action) { focused ->
        BarCircle(focused, Modifier.fillMaxSize()) {
            Icon(
                icon,
                contentDescription = description,
                tint = if (focused) C.OnAccent else tint ?: C.content(false, enabled).copy(alpha = 0.8f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
