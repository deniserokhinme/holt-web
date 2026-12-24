package dev.erokhin.holt.web.state

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dev.erokhin.holt.web.data.Prefs
import dev.erokhin.holt.web.engine.AdBlockState
import dev.erokhin.holt.web.engine.AddonManager
import dev.erokhin.holt.web.engine.BrowserEngine
import dev.erokhin.holt.web.engine.PageHelper
import dev.erokhin.holt.web.R
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension

/** An add-on popup (e.g. the uBlock panel) shown over the page. */
class AddonPopup(val ext: WebExtension, val session: GeckoSession)

/**
 * Installed add-ons as the UI sees them: the list, uBlock's state, toolbar buttons with icons
 * and badges, and add-on popups over the page.
 */
class AddonsController(
    private val engine: BrowserEngine,
    private val nav: Navigator,
    private val toasts: Toaster,
    private val prefs: Prefs,
) {
    private val manager = AddonManager(engine.runtime)
    private val handler = Handler(Looper.getMainLooper())

    var adBlock by mutableStateOf(AdBlockState.CHECKING)
        private set
    var adBlockError by mutableStateOf<String?>(null)
        private set
    var extensions by mutableStateOf<List<WebExtension>>(emptyList())
        private set
    var pinned by mutableStateOf(prefs.pinnedAddons)
        private set
    val icons = mutableStateMapOf<String, ImageBitmap>()

    private val defaultActions = mutableStateMapOf<String, WebExtension.Action>()
    private val pageActions = mutableStateMapOf<String, WebExtension.Action>()
    /** Which add-ons each tab's session already has its buttons wired for; closed tabs drop out by themselves. */
    private val attachedSessions = java.util.WeakHashMap<GeckoSession, MutableSet<String>>()

    var popup by mutableStateOf<AddonPopup?>(null)
        private set
    private var popupSerial = 0

    /** Where the popup's web view is on screen, for the cursor. Set by the popup view. */
    var popupView: android.view.View? = null
    var popupRect: Rect = Rect.Zero

    /** The part of the screen the popup shows; its web view can be taller and scroll inside it. */
    var popupArea: Rect = Rect.Zero

    /** Scrolls the popup inside [popupArea] by px; returns how far it moved (0 at the end). */
    var popupScroller: ((Float) -> Float)? = null

    fun start() {
        manager.setup()
        refresh()
    }

    // --- List ---

    fun refresh() {
        manager.list { list ->
            extensions = list.filter { it.id != PageHelper.ID }.sortedBy { it.metaData.name ?: it.id }
            list.forEach { ext ->
                engine.tabs.forEach { tab -> attach(ext, tab.session) }
                if (ext.id !in icons) {
                    ext.metaData.icon.getBitmap(96).accept({ bmp ->
                        if (bmp != null) icons[ext.id] = bmp.asImageBitmap()
                    }, { })
                }
            }
            if (adBlock != AdBlockState.INSTALLING) {
                val ubo = list.firstOrNull { it.id == AddonManager.UBO_ID }
                adBlock = when {
                    ubo == null -> if (adBlock == AdBlockState.FAILED) AdBlockState.FAILED else AdBlockState.NOT_INSTALLED
                    !ubo.metaData.enabled -> AdBlockState.DISABLED
                    else -> AdBlockState.ACTIVE
                }
            }
        }
    }

    fun installAdBlock() = manager.installAdBlock(::onAdBlockState)

    private fun onAdBlockState(state: AdBlockState, failure: Throwable?) {
        val error = failure?.let { AddonManager.describe(it, toasts.res()) }
        adBlock = state
        adBlockError = error
        when (state) {
            AdBlockState.ACTIVE -> toasts.show(R.string.addons_ad_block_installed)
            AdBlockState.FAILED -> toasts.show {
                getString(R.string.addons_ad_block_failed, error ?: getString(R.string.addons_unknown_error))
            }
            else -> Unit
        }
        if (state == AdBlockState.ACTIVE || state == AdBlockState.FAILED) refresh()
    }

    fun install(url: String) {
        toasts.show(R.string.addons_installing_toast)
        manager.install(url) { result ->
            result.fold(
                { ext -> toasts.show { getString(R.string.addons_installed_name, ext.metaData.name ?: getString(R.string.addons_an_addon)) } },
                { e -> toasts.show { getString(R.string.addons_install_failed, AddonManager.describe(e, this)) } },
            )
            refresh()
        }
    }

    /** Add-ons offered by Holt Web (welcome screen) that are being installed, by id. */
    var installing by mutableStateOf<Set<String>>(emptySet())
        private set

    fun isInstalled(id: String) = extensions.any { it.id == id }

    /** Installs an add-on offered by Holt Web and pins its button to the top bar. */
    fun installOffered(id: String, url: String) {
        if (id in installing) return
        installing = installing + id
        manager.install(url) { result ->
            installing = installing - id
            result.fold(
                { ext ->
                    if (ext.id !in pinned) togglePin(ext)
                    toasts.show { getString(R.string.addons_installed_name, ext.metaData.name ?: getString(R.string.addons_an_addon)) }
                },
                { e -> toasts.show { getString(R.string.addons_install_failed, AddonManager.describe(e, this)) } },
            )
            refresh()
        }
    }

    fun setEnabled(ext: WebExtension, enabled: Boolean) = manager.setEnabled(ext, enabled) { refresh() }

    fun uninstall(ext: WebExtension) = manager.uninstall(ext) {
        toasts.show { getString(R.string.addons_removed, ext.metaData.name ?: getString(R.string.addons_an_addon)) }
        refresh()
    }

    fun update(ext: WebExtension) = manager.update(ext) {
        toasts.show(R.string.addons_checked_updates)
        refresh()
    }

    fun openOptions(ext: WebExtension) {
        val options = ext.metaData.optionsPageUrl ?: return
        engine.load(options)
        nav.show(Screen.BROWSER)
    }

    fun openStore() {
        engine.load(AddonManager.STORE_URL)
        nav.show(Screen.BROWSER)
    }

    // --- Toolbar buttons ---

    fun pinnedExtensions(): List<WebExtension> = extensions.filter { it.id in pinned && it.metaData.enabled }

    fun togglePin(ext: WebExtension) {
        val next = if (ext.id in pinned) pinned - ext.id else pinned + ext.id
        prefs.pinnedAddons = next
        pinned = next
    }

    /** The add-on's toolbar button for the current page (badge, title). */
    fun actionFor(id: String): WebExtension.Action? {
        val def = defaultActions[id]
        val page = pageActions[id]
        return if (page != null && def != null) page.withDefault(def) else page ?: def
    }

    /** New page: per-page button values (badges) start over. */
    fun onNavigated() {
        pageActions.clear()
    }

    /** Click on an add-on button: opens its popup, or its settings if it has no popup. */
    fun click(ext: WebExtension) {
        if (popup?.ext?.id == ext.id) {
            closePopup()
            return
        }
        val serial = popupSerial
        actionFor(ext.id)?.click()
        // If no popup shows up quickly, open it ourselves.
        handler.postDelayed({ if (popupSerial == serial) openPopupFallback(ext) }, 700)
    }

    fun closePopup() {
        popup?.session?.close()
        popup = null
        popupView = null
        popupRect = Rect.Zero
        popupArea = Rect.Zero
        nav.close(Overlay.POPUP)
    }

    /** A new tab: its add-on buttons report to us too. */
    fun onSessionCreated(session: GeckoSession) {
        extensions.forEach { attach(it, session) }
    }

    private fun attach(ext: WebExtension, session: GeckoSession) {
        if (attachedSessions.getOrPut(session) { HashSet() }.add(ext.id)) {
            manager.attachActions(ext, session, actionListener)
        }
    }

    private val actionListener = object : AddonManager.ActionListener {
        override fun onAction(ext: WebExtension, action: WebExtension.Action, tab: Boolean) {
            if (tab) pageActions[ext.id] = action else defaultActions[ext.id] = action
        }

        override fun onPopup(ext: WebExtension, toggle: Boolean): GeckoResult<GeckoSession>? {
            val current = popup
            if (current != null) {
                closePopup()
                if (toggle && current.ext.id == ext.id) return null
            }
            return GeckoResult.fromValue(newPopupSession(ext))
        }
    }

    private fun newPopupSession(ext: WebExtension): GeckoSession {
        val session = GeckoSession()
        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onCloseRequest(session: GeckoSession) {
                closePopup()
            }
        }
        session.open(engine.runtime)
        popupSerial++
        popup = AddonPopup(ext, session)
        // Over the bar it was opened from: Back goes back to its button.
        nav.overlay = Overlay.POPUP
        return session
    }

    /**
     * Opens the add-on's panel ourselves when it didn't answer the button click.
     * uBlock Origin's panel for Firefox on Android is popup-fenix.html.
     */
    private fun openPopupFallback(ext: WebExtension) {
        val base = ext.metaData.baseUrl
        val page = if (ext.id == AddonManager.UBO_ID) "popup-fenix.html" else null
        when {
            page != null -> newPopupSession(ext).loadUri(base.trimEnd('/') + "/" + page)
            ext.metaData.optionsPageUrl != null -> openOptions(ext)
            else -> toasts.show { getString(R.string.addons_no_panel, ext.metaData.name ?: getString(R.string.addons_this_addon)) }
        }
    }
}
