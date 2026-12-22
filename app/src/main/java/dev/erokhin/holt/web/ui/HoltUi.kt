package dev.erokhin.holt.web.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.i18n.Languages
import android.content.ContextWrapper
import android.content.res.Resources
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import dev.erokhin.holt.web.state.Overlay
import dev.erokhin.holt.web.state.Screen
import dev.erokhin.holt.web.ui.browser.*
import dev.erokhin.holt.web.ui.components.*
import dev.erokhin.holt.web.ui.downloads.*
import dev.erokhin.holt.web.ui.history.*
import dev.erokhin.holt.web.ui.home.*
import dev.erokhin.holt.web.ui.settings.*
import dev.erokhin.holt.web.ui.theme.*

/** The whole UI: the browser underneath, panels over it, the other screens on top. */
@Composable
fun HoltUi(app: HoltApp) {
    val cursor = app.cursor
    val bounds = remember { arrayOf(Rect.Zero, Rect.Zero) } // screen, page

    // The app's own language, not the TV's: stringResource() reads the chosen one, switching redraws.
    val activity = LocalContext.current
    val configuration = LocalConfiguration.current
    val locale = app.languages.locale
    val localized = remember(activity, configuration, locale) {
        val res = Languages.localized(activity, locale, configuration).resources
        object : ContextWrapper(activity) {
            override fun getResources(): Resources = res
        }
    }
    // Every Text picks up the chosen interface font.
    CompositionLocalProvider(
        LocalContext provides localized,
        LocalConfiguration provides localized.resources.configuration,
        LocalTextStyle provides TextStyle(
        fontFamily = C.Font,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
        // Selected items grow; without this, scaled text is drawn with different hinting and looks like another font.
        textMotion = androidx.compose.ui.text.style.TextMotion.Animated,
    )) {
        Box(
            Modifier
                .fillMaxSize()
                .background(C.Bg)
                .onGloballyPositioned {
                    bounds[0] = it.boundsInRoot()
                    cursor.setBounds(bounds[0], bounds[1])
                },
        ) {
            BrowserLayer(app) { rect ->
                bounds[1] = rect
                cursor.setBounds(bounds[0], bounds[1])
            }
            Panels(app)
        }
    }
}

/** Everything over the page: panels, cursor, the other screens, dialogs. */
@Composable
private fun Panels(app: HoltApp) {
    val nav = app.nav
    val cursor = app.cursor
    val fullScreen = app.browser.fullScreen
    LaunchedEffect(fullScreen) { app.video.onFullScreen(fullScreen) }
    Box(Modifier.fillMaxSize()) {
        if (nav.browsing) {
            when (nav.overlay) {
                Overlay.MENU -> MenuDrawer(app)
                Overlay.QUICK -> QuickHistoryPanel(app)
                Overlay.POPUP -> AddonPopupPanel(app)
                Overlay.CONTEXT -> ContextMenu(app)
                Overlay.ADDRESS -> AddressEditor(app)
                Overlay.SITE -> SitePanel(app)
                Overlay.TABS -> TabsOverlay(app)
                Overlay.NONE -> Unit
            }
        }
        val cursorShown = nav.browsing && !nav.showImagePicker && nav.qr == null && !nav.barFocus &&
            (nav.overlay == Overlay.NONE || nav.overlay == Overlay.POPUP)
        if (cursorShown) CursorLayer(app)

        when (nav.screen) {
            Screen.HOME -> HomeScreen(app)
            Screen.HISTORY -> HistoryScreen(app)
            Screen.SETTINGS -> SettingsScreen(app)
            Screen.DOWNLOADS -> DownloadsScreen(app)
            Screen.BROWSER -> Unit
        }
        if (nav.screen == Screen.HOME && nav.overlay == Overlay.ADDRESS) AddressEditor(app)

        // The page can take focus only while it is on screen.
        SideEffect {
            val pageActive = nav.browsing && nav.overlay == Overlay.NONE && !nav.barFocus && app.engine.stall == null &&
                app.controllers.asking == null && nav.openLink == null
            val view = app.engine.view
            // Hand the focus back to our UI, or the D-pad keeps going to the page.
            if (!pageActive && view.hasFocus()) view.clearFocus()
            view.isFocusable = pageActive
            view.isFocusableInTouchMode = pageActive
        }
        LaunchedEffect(app.settings.cursorSpeed) {
            cursor.speedFactor = app.settings.cursorSpeed
        }
        LaunchedEffect(app.settings.modeWheelMs) {
            cursor.wheel.delayMs = app.settings.modeWheelMs
        }

        if (nav.showImagePicker) ImagePicker(app)
        if (nav.qr != null) LinkQrPanel(app)
        if (nav.license != null && nav.screen == Screen.SETTINGS) LicensePanel(app)
        if (nav.clearHistory) dev.erokhin.holt.web.ui.history.ClearHistoryDialog(app)
        KeyCaptureOverlay(app)
        if (nav.openLink != null) dev.erokhin.holt.web.ui.browser.OpenLinkDialog(app)
        if (app.controllers.asking != null) dev.erokhin.holt.web.ui.settings.ControllerQuestion(app)
        if (app.engine.stall != null) StallDialog(app)
        if (app.updates.dialog) dev.erokhin.holt.web.ui.settings.UpdateDialog(app)
        if (app.welcomeShown) Welcome(app)
        DownloadPill(app)
        Toast(app.toasts)
    }
}
