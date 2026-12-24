package dev.erokhin.holt.web.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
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
import dev.erokhin.holt.web.state.Layer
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
    // Colors and the font follow the settings.
    // (Set in the composition itself, not after it: the first frame already has them.)
    C.use(theme = { app.settings.themeId }, accent = { app.settings.accent }, font = { app.settings.fontId })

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
        // The screen (the browser's page takes its own focus, see below).
        if (nav.screen != Screen.BROWSER) {
            LayerBox(nav, null) {
                when (nav.screen) {
                    Screen.HOME -> HomeScreen(app)
                    Screen.HISTORY -> HistoryScreen(app)
                    Screen.SETTINGS -> SettingsScreen(app)
                    Screen.DOWNLOADS -> DownloadsScreen(app)
                    Screen.BROWSER -> Unit
                }
            }
        }
        // Panels, in the order they were opened (one may lie on another).
        for (layer in nav.stack) {
            if (layer !is Layer.Panel) continue
            key(layer) {
                LayerBox(nav, layer) {
                    when (layer.id) {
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
            }
        }
        // Over the page, and over an add-on's popup, which it drives too.
        if (nav.pageHasKeys) CursorLayer(app)

        // The page can take focus only while it is on screen with nothing over it.
        SideEffect {
            val pageActive = nav.browsing && nav.top == null
            val view = app.engine.view
            // Hand the focus back to our UI, or the D-pad keeps going to the page.
            if (!pageActive && view.hasFocus()) view.clearFocus()
            view.isFocusable = pageActive
            view.isFocusableInTouchMode = pageActive
        }
        LaunchedEffect(app.settings.cursorSpeed) {
            cursor.speedFactor = app.settings.cursorSpeed
        }

        KeyCaptureOverlay(app)
        // Dialogs, in the order they came up.
        for (layer in nav.stack) {
            if (layer !is Layer.Dialog) continue
            key(layer::class) {
                LayerBox(nav, layer) {
                    when (layer) {
                        is Layer.Qr -> LinkQrPanel(app)
                        Layer.ImagePicker -> ImagePicker(app)
                        is Layer.License -> if (nav.screen == Screen.SETTINGS) LicensePanel(app)
                        Layer.ClearHistory -> ClearHistoryDialog(app)
                        is Layer.OpenLink -> OpenLinkDialog(app)
                        Layer.DeviceQuestion -> ControllerQuestion(app)
                        Layer.Stall -> StallDialog(app)
                        Layer.Update -> UpdateDialog(app)
                        Layer.Welcome -> Welcome(app)
                    }
                }
            }
        }
        DownloadPill(app)
        Toast(app.toasts)
    }
}
