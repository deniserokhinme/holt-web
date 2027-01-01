package dev.erokhin.holt.web

import dev.erokhin.holt.web.state.CursorSource
import dev.erokhin.holt.web.state.Gesture
import dev.erokhin.holt.web.input.Remote
import dev.erokhin.holt.web.util.Press
import android.content.Context
import android.net.Uri
import dev.erokhin.holt.web.data.Prefs
import dev.erokhin.holt.web.data.RemoteAction
import dev.erokhin.holt.web.data.SiteAgents
import dev.erokhin.holt.web.data.SiteZooms
import dev.erokhin.holt.web.data.Store
import dev.erokhin.holt.web.data.Thumbnails
import dev.erokhin.holt.web.engine.BrowserEngine
import dev.erokhin.holt.web.engine.PageHelper
import dev.erokhin.holt.web.engine.Tab
import dev.erokhin.holt.web.i18n.Languages
import dev.erokhin.holt.web.state.CursorController
import dev.erokhin.holt.web.input.InputManager
import dev.erokhin.holt.web.input.KeyRouter
import dev.erokhin.holt.web.state.AddonsController
import dev.erokhin.holt.web.state.BrowserController
import dev.erokhin.holt.web.state.Controllers
import dev.erokhin.holt.web.state.Downloads
import dev.erokhin.holt.web.state.ExternalPlayer
import dev.erokhin.holt.web.state.HoltDrop
import dev.erokhin.holt.web.state.KeyBindings
import dev.erokhin.holt.web.state.Library
import dev.erokhin.holt.web.state.Mode
import dev.erokhin.holt.web.state.Modes
import dev.erokhin.holt.web.state.ScrollMode
import dev.erokhin.holt.web.state.SelectMode
import dev.erokhin.holt.web.state.VideoMode
import dev.erokhin.holt.web.state.ZoomMode
import dev.erokhin.holt.web.state.Navigator
import dev.erokhin.holt.web.state.Overlay
import dev.erokhin.holt.web.state.Layer
import dev.erokhin.holt.web.state.PageTools
import dev.erokhin.holt.web.state.Screen
import dev.erokhin.holt.web.state.SessionKeeper
import dev.erokhin.holt.web.state.SettingsController
import dev.erokhin.holt.web.state.SharedPictures
import dev.erokhin.holt.web.state.Toaster
import dev.erokhin.holt.web.state.Updater
import dev.erokhin.holt.web.state.VideoControls
import dev.erokhin.holt.web.state.Watching
import org.mozilla.geckoview.GeckoSession

/**
 * The app's composition root: builds the engine and every controller and wires them together.
 * The UI receives this object and reads the controller it needs (`app.browser`, `app.nav`, …).
 */
class HoltApp(context: Context) {
    private val prefs = Prefs(context)

    /**
     * Leaves the app (to the TV's home), as Back does when there's nothing left to close: the
     * pages stop, the tabs are kept. Set by the activity.
     */
    var exit: () -> Unit = {}

    /** The app's language (Settings → Appearance, the intro's first card); loaded before anything shows a text. */
    val languages = Languages(context, saved = { prefs.language }, save = { prefs.language = it }).apply { start() }

    val toasts = Toaster(res = { languages.resources })
    val engine = BrowserEngine(context)
    val nav = Navigator(hasPage = { engine.current.hasPage })
    private val store = Store(context)
    val library = Library(store, toasts, Thumbnails(context.filesDir))
    val watching = Watching(store)
    private val agents = SiteAgents(prefs.siteChrome, save = { prefs.siteChrome = it })
    val browser = BrowserController(engine, nav, library, toasts, prefs, agents)
    val addons = AddonsController(engine, nav, toasts, prefs)
    private val helper = PageHelper(engine)
    private val zooms = SiteZooms(prefs.siteZooms, save = { prefs.siteZooms = it }, default = prefs.defaultZoom, keep = { prefs.saveHistory })
    val page = PageTools(engine, helper, nav, toasts, zooms, closePopup = addons::closePopup)
    val player = ExternalPlayer(context, engine, helper, toasts)
    val settings = SettingsController(prefs, engine, toasts, context.filesDir)
    private val pictures = SharedPictures(context, browser, toasts)
    val keys = KeyBindings(prefs, toasts)
    val controllers = Controllers(prefs)

    /** Every key and controller motion comes in here (from MainActivity): one object per device. */
    // The guess counts too: a phone app not answered for yet (put off, or not asked over a film)
    // still gets its tap streaks and its two-tap long press.
    val input = InputManager(controllers::kindOrGuess)
    val cursor = CursorController(engine, { input.all }, CursorEvents())
    val video = VideoControls(helper, browser, nav, cursor, res = { languages.resources })

    /** The cursor's modes (scroll, zoom, video controls, selecting text): one at a time. */
    val modes = Modes(
        listOf(
            SelectMode(cursor, begin = ::selectAtCursor),
            ZoomMode(page),
            // Full screen, "start" gives the buttons to the video (see VideoControls.start).
            VideoMode(video),
            ScrollMode(cursor),
        ),
    )
    private val session = SessionKeeper(engine, context.filesDir)
    val updates = Updater(context, prefs, toasts)
    /** The companion app for sending from phones and computers: installed from here if wanted. */
    val holtDrop = HoltDrop(context, toasts)
    /** Files from sites, in the TV's Download folder. */
    val downloads = Downloads(context, engine.runtime, toasts)

    /** This start brought back the last session's tabs (a link from outside then gets its own tab). */
    private var restored = false

    init {
        // Sites get the same language (Accept-Language, navigator.languages).
        languages.onChange = { engine.runtime.settings.setLocales(Languages.webLocales(it)) }
        languages.onChange(languages.locale)
        settings.applyAppearance()
        settings.onDefaultZoom = page::onDefaultZoom
        engine.setDefaultDesktop(prefs.desktopMode)
        engine.events = EngineEvents()
        library.keepHistory = { settings.saveHistory }
        library.autoClearRule = { settings.autoClear }
        // Which sites were zoomed is history too.
        library.onAllCleared = zooms::clear
        // A download shows its progress on the Downloads screen (Back returns to the site); not
        // over a film, the intro, a dialog, typing or a remote button being assigned: then the
        // corner card shows it.
        downloads.onStarted = {
            val busy = browser.fullScreen || keys.capturing != null || nav.dialog || nav.typing
            if (!busy) nav.showDownloads()
        }
        library.autoClear(sessionEnd = true)
        helper.listener = page.helperListener
        // Part of the history: off with it.
        watching.enabled = { settings.saveHistory && settings.rememberVideos }
        watching.seek = { helper.resume(it) }
        // "Continue from …?" up: seeking stops at where it stopped last time on its way, and once
        // the video's been sent somewhere, the question is answered.
        video.snapPoint = { watching.offerShown()?.position }
        video.onSeeked = { watching.dismiss() }
        helper.progressListener = { session, progress ->
            engine.tabs.firstOrNull { it.session === session }?.let { tab ->
                watching.onProgress(tab.url, tab.title, tab.incognito, tab === engine.current, progress)
            }
        }
        cursor.popupTarget = {
            val view = addons.popupView
            if (view != null && addons.popup != null) view to addons.popupRect else null
        }
        cursor.popupArea = { if (addons.popup != null) addons.popupArea else null }
        cursor.popupScroller = { dy -> addons.popupScroller?.invoke(dy) ?: 0f }
        page.onMenuOpened = { cursor.letGoFinger() }
        // No long-press menu over a dialog that isn't a panel.
        page.busy = { nav.dialog }
        input.router = KeyRouter(RouterHost())
        // "What is this device?" waits for a calm moment: not over a film, while typing, or in a dialog.
        controllers.canAsk = { keys.capturing == null && !nav.dialog && !browser.fullScreen && !nav.typing }
        // Dialogs whose state lives elsewhere go on the stack too: the top one has the keys.
        engine.onStall = { nav.shown(Layer.Stall, it) }
        controllers.onAsking = { nav.shown(Layer.DeviceQuestion, it) }
        updates.onDialog = { nav.shown(Layer.Update, it) }
        if (!settings.welcomeDone) nav.tour = true
    }

    /**
     * The intro cards (what Holt Web is, add-ons and uBlock Origin, Holt Drop, history, the remote):
     * on the first launch, and again whenever opened from Settings → About.
     */
    val welcomeShown: Boolean
        get() = nav.tour

    fun showIntro() {
        nav.tourPage = 0
        nav.tour = true
    }

    fun answerWelcome(installAdBlock: Boolean) {
        settings.finishWelcome()
        nav.tour = false
        nav.tourPage = 0
        if (installAdBlock) addons.installAdBlock()
    }

    fun start() {
        addons.start()
        helper.install()
        // Settings → Sites & data → When Holt Web starts.
        if (settings.restoreSession && session.restore()) {
            restored = true
            if (browser.hasPage) nav.show(Screen.BROWSER)
        }
        // Settings → About → Check for new versions automatically.
        updates.checkIfDue()
    }

    /** The app goes to the background: keep the open tabs for the next start. */
    fun saveSession() = session.saveNow()

    /**
     * Holt Web is off the screen (the TV's Home, another app, Back from the home screen): a film
     * that was playing pauses, so it doesn't go on unseen and continues from there on return.
     */
    fun leftScreen() = helper.pauseAllVideos()

    /** The activity is destroyed (closed, or made again): the receivers registered with it go. */
    fun detach() {
        updates.unregister()
        holtDrop.unregister()
    }

    fun close() {
        library.autoClear(sessionEnd = true)
        engine.close()
    }

    /**
     * Another app asked us to open something (Holt Drop: a link or a photo). A link opens as
     * Settings → Sites & data → Links from other apps says: a normal tab, incognito, or ask.
     */
    fun openFromOutside(uri: Uri, type: String?) {
        if (uri.scheme == "content") {
            pictures.open(uri, type)
            return
        }
        when (settings.outsideLinks) {
            SettingsController.LinkOpening.NORMAL -> openOutsideLink(uri.toString(), incognito = false)
            SettingsController.LinkOpening.INCOGNITO -> openOutsideLink(uri.toString(), incognito = true)
            SettingsController.LinkOpening.ASK -> nav.openLink = uri.toString()
        }
    }

    /** The answer to "normal tab or incognito?"; [remember] stops the question for good. */
    fun answerOpenLink(incognito: Boolean, remember: Boolean) {
        val url = nav.openLink ?: return
        nav.openLink = null
        if (remember) {
            settings.changeOutsideLinks(
                if (incognito) SettingsController.LinkOpening.INCOGNITO else SettingsController.LinkOpening.NORMAL,
            )
        }
        openOutsideLink(url, incognito)
    }

    private fun openOutsideLink(url: String, incognito: Boolean) {
        when {
            incognito -> browser.openInNewTab(url, incognito = true, quiet = true)
            // Don't replace the page that was just brought back, nor load into an incognito tab.
            (restored && browser.hasPage) || browser.incognito -> {
                restored = false
                browser.openInNewTab(url, incognito = false)
            }
            else -> browser.open(url)
        }
    }

    /** Runs a remote-button action (Settings → Remote buttons). [repeat]: the button is held (see RemoteAction.repeats). */
    fun perform(action: RemoteAction, repeat: Boolean = false) {
        cursor.cancelSelection()
        // Any other action (a menu, scroll mode, video controls, another screen) ends zoom mode.
        if (action != RemoteAction.ZOOM_MODE && action != RemoteAction.ZOOM_IN && action != RemoteAction.ZOOM_OUT) page.stopZoomMode()
        val browsing = nav.browsing
        when (action) {
            RemoteAction.MENU -> {
                if (!browsing && browser.hasPage) nav.show(Screen.BROWSER)
                if (nav.browsing) nav.toggle(Overlay.MENU)
            }
            RemoteAction.TOP_BAR -> nav.enterTopBar(browser.fullScreen)
            RemoteAction.ADDRESS -> if (browsing) nav.editAddress() else nav.searchFromHome()
            RemoteAction.RELOAD -> browser.reload()
            RemoteAction.LIKE -> browser.toggleLike()
            RemoteAction.QUICK_HISTORY -> if (browsing) nav.showQuick() else nav.showHistory()
            RemoteAction.HISTORY -> nav.showHistory()
            RemoteAction.TABS -> browser.showTabs()
            RemoteAction.NEW_TAB -> browser.newTab()
            RemoteAction.HOME -> nav.show(Screen.HOME)
            RemoteAction.BACK -> if (browser.canGoBack) browser.goBack()
            RemoteAction.FORWARD -> if (browser.canGoForward) browser.goForward()
            RemoteAction.SCROLL_MODE -> if (browsing && nav.top == null) modes.toggle(Mode.SCROLL)
            RemoteAction.VIDEO_CONTROLS -> if (browsing && browser.hasPage && nav.top == null) {
                // Full screen the button switches between the video and the cursor; on a page it's a mode.
                if (browser.fullScreen) {
                    modes.leaveAll(except = Mode.VIDEO)
                    video.toggle()
                } else {
                    modes.toggle(Mode.VIDEO)
                }
            }
            RemoteAction.PAGE_DOWN -> if (browsing) cursor.scrollPage(0.85f)
            RemoteAction.PAGE_UP -> if (browsing) cursor.scrollPage(-0.85f)
            RemoteAction.ZOOM_MODE -> if (page.zoomMode) page.stopZoomMode() else if (onPage()) modes.enter(Mode.ZOOM)
            RemoteAction.ZOOM_IN -> if (onPage()) page.stepZoom(PageTools.ZOOM_STEP, repeat)
            RemoteAction.ZOOM_OUT -> if (onPage()) page.stepZoom(-PageTools.ZOOM_STEP, repeat)
        }
    }

    /** Something over Settings that has the focus (a dialog, a panel, the intro). */
    fun coversSettings(): Boolean = nav.dialog

    /** A page is on screen with nothing over it. */
    private fun onPage(): Boolean = nav.browsing && browser.hasPage && nav.top == null

    /**
     * The Back button, from the innermost thing outwards. Returns false when there's nothing left
     * to close (the app should go to the background).
     */
    fun back(): Boolean {
        val top = nav.top
        when {
            // Back on the intro: the previous card; on the first one, close it.
            top == Layer.Welcome -> if (nav.tourPage > 0) nav.tourPage-- else answerWelcome(installAdBlock = false)
            top == Layer.Stall -> engine.keepWaiting()
            top == Layer.DeviceQuestion -> controllers.askLater()
            top == Layer.Update -> updates.closeDialog()
            top is Layer.Dialog -> nav.remove(top)
            // "Continue from …?" — no: the video goes on from where it is.
            nav.overlay == Overlay.NONE && watching.dismiss() -> Unit
            // Selecting text: Back cancels it (the mode decides, see state/CursorModes).
            cursor.selecting -> modes.back()
            top == Layer.Bar -> nav.leaveTopBar()
            top == Layer.Panel(Overlay.CONTEXT) -> page.closeMenu()
            top == Layer.Panel(Overlay.POPUP) -> addons.closePopup()
            top == Layer.Panel(Overlay.TABS) -> {
                nav.close(Overlay.TABS)
                if (!browser.hasPage && nav.top == null) nav.show(Screen.HOME)
            }
            // A panel: the one under it (or the bar it was opened from) gets the keys back.
            top is Layer.Panel -> nav.close(top.id)
            // In Settings, Back first ends a slider's change, then goes back to the list of sections.
            nav.screen == Screen.SETTINGS && nav.settingsBack?.invoke() == true -> Unit
            nav.screen == Screen.HISTORY || nav.screen == Screen.SETTINGS || nav.screen == Screen.DOWNLOADS -> nav.leaveSecondary()
            // Zoom mode, video controls, scroll mode: Back leaves them first.
            nav.screen == Screen.BROWSER && modes.back() -> Unit
            nav.screen == Screen.BROWSER -> browser.back()
            // From home: an empty extra tab closes; otherwise back to the open site.
            browser.closeEmptyTab() -> Unit
            browser.hasPage -> nav.show(Screen.BROWSER)
            else -> return false
        }
        return true
    }

    /** Starts selecting text right where the cursor is (the menu's Mode → Select text). */
    private fun selectAtCursor() {
        val rect = cursor.pageRect
        if (nav.overlay == Overlay.NONE && page.beginSelection(cursor.x - rect.left, cursor.y - rect.top)) cursor.beginSelection()
    }

    private inner class EngineEvents : BrowserEngine.Events {
        override fun onVisit(tab: Tab, url: String) {
            if (tab === engine.current) {
                addons.onNavigated()
                page.onPageChanged(url)
                video.stop()
                watching.onPageChanged()
            }
            if (!tab.incognito) library.recordVisit(url)
        }

        override fun onTabSwitched(tab: Tab) {
            video.stop()
            watching.onPageChanged()
            addons.onNavigated()
            page.onPageChanged(tab.url)
        }

        override fun onTitle(tab: Tab, title: String) {
            if (!tab.incognito) library.recordTitle(tab.url, title)
        }

        override fun onExtensionLink(url: String) = addons.install(url)

        /**
         * A file instead of a page: the Downloads screen opens. A tab opened just for it (a link to
         * a new window) is left empty: close it. (The last tab stays; Back from Downloads goes
         * home when it has no page.)
         */
        override fun onDownload(tab: Tab, response: org.mozilla.geckoview.WebResponse) {
            downloads.start(response)
            if (tab.hasPage) return
            // Not from inside the engine's own callback: the session is still busy handing it over.
            engine.view.post {
                if (!tab.hasPage && tab in engine.tabs && engine.tabs.size > 1) engine.closeTab(tab.id)
            }
        }

        override fun onContextMenu(element: GeckoSession.ContentDelegate.ContextElement) = page.onContextMenu(element)

        override fun onSelection(selection: GeckoSession.SelectionActionDelegate.Selection?) = page.onSelection(selection)

        /** Liked pages keep their latest screenshot for the home screen. */
        override fun onThumbnail(tab: Tab, bitmap: android.graphics.Bitmap) {
            if (!tab.incognito && library.isLiked(tab.url)) library.thumbnails.save(tab.url, bitmap)
        }

        override fun onSessionCreated(session: GeckoSession) {
            addons.onSessionCreated(session)
            helper.attach(session)
        }

        override fun onTabsChanged() {
            page.onTabsChanged()
            session.scheduleSave()
        }

        /** A crashed page, or a frozen one the user chose to leave, was closed: go home. */
        override fun onContentFailed(url: String, crashed: Boolean) {
            nav.barFocus = false
            nav.show(Screen.HOME)
            if (!crashed) return
            val host = url.substringAfter("://").substringBefore('/').removePrefix("www.")
            toasts.show { getString(R.string.browser_crashed, host.ifBlank { getString(R.string.browser_the_page) }) }
        }
    }

    private inner class CursorEvents : CursorController.Callbacks {
        private val pageRect get() = cursor.pageRect

        override fun onPress() = page.onPress()

        override fun onRelease() = page.onRelease()

        override fun onLongPress() = page.onLongPress()

        override fun onRightEdgePush() = edge(keys.rightEdge)

        override fun onLeftEdgePush() = edge(keys.leftEdge)

        /** Settings → Remote buttons → Screen edges; nothing chosen lets the cursor just stop there. */
        private fun edge(action: RemoteAction?): Boolean {
            perform(action ?: return false)
            return true
        }

        override fun onTopEdgePush() = nav.enterTopBar(browser.fullScreen, cursor.x)

        override fun onSelectionMove(x: Float, y: Float) = page.extendSelection(x - pageRect.left, y - pageRect.top)

        override fun onSelectionDone() = page.finishSelection()

        override fun onSelectionCancel() = page.cancelSelection()
    }

    /** What KeyRouter needs of the app. */
    private inner class RouterHost : KeyRouter.Host {
        override val capturing get() = keys.capturing != null
        override fun assign(code: Int, hold: Boolean) = keys.assign(code, hold)
        override fun takenBySystem(code: Int) = keys.takenBySystem(code)
        override fun stopCapturing() {
            keys.capturing = null
        }

        override fun actionFor(code: Int, hold: Boolean) = keys.map.actionFor(code, hold)
        override fun hasHold(code: Int) = keys.map.hasHold(code)
        override fun perform(action: RemoteAction, repeat: Boolean) = this@HoltApp.perform(action, repeat)

        override val asking get() = controllers.asking != null
        override fun observe(press: Press, from: Remote) {
            if (!Controllers.isPointerKey(press.code)) return
            controllers.observe(from.key, from.name, press.down, press.repeat, press.heldMs, from.phoneService, from.software)
        }

        override fun cancelPendingMenu() = page.cancelPendingMenu()
        override fun back() = this@HoltApp.back()
        override fun exit() = this@HoltApp.exit()

        override val typing get() = nav.typing
        override val dialog get() = nav.dialog
        override val pageHasKeys get() = nav.pageHasKeys

        override fun pageKey(press: Press): Boolean {
            // The temporary mode that's on takes its keys first: zoom, video controls, scroll, select.
            if (modes.onKey(press)) return true
            if (modes.current != null) return false
            // "Continue from …?" takes OK while it's up.
            if (nav.overlay == Overlay.NONE && watching.onKey(press)) return true
            // A full-screen video takes OK and ◀ ▶ (▲ ▼ give them back to the cursor).
            return video.onKey(press)
        }

        override val cursorX get() = cursor.x
        override val cursorY get() = cursor.y
        override fun onGesture(g: Gesture, from: CursorSource) = cursor.onGesture(g, from)
    }
}
