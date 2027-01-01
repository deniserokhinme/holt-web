package dev.erokhin.holt.web.state

import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.data.Prefs
import dev.erokhin.holt.web.data.SiteAgents
import dev.erokhin.holt.web.engine.BrowserEngine
import dev.erokhin.holt.web.engine.SiteData
import dev.erokhin.holt.web.engine.Tab
import dev.erokhin.holt.web.util.hostOf

/** The page on screen and the tabs: opening, navigation, site version, cookies. */
class BrowserController(
    val engine: BrowserEngine,
    private val nav: Navigator,
    private val library: Library,
    private val toasts: Toaster,
    private val prefs: Prefs,
    private val agents: SiteAgents,
) {
    init {
        engine.chromeFor = agents::isChrome
    }

    private val siteData = SiteData(engine.runtime)

    val tab: Tab get() = engine.current
    val url: String get() = tab.url
    val title: String get() = tab.title
    val progress: Int get() = tab.progress
    val canGoBack: Boolean get() = tab.canGoBack
    val canGoForward: Boolean get() = tab.canGoForward
    val fullScreen: Boolean get() = tab.fullScreen
    val hasPage: Boolean get() = tab.hasPage

    val liked: Boolean get() = hasPage && library.isLiked(url)

    fun toggleLike() {
        if (!hasPage) return
        library.toggleLike(url, title)
        // A new like gets its picture for the home screen right away.
        if (library.isLiked(url)) engine.captureThumbnail()
    }

    /** Opens an address or searches for the text, in the tab on screen. */
    fun open(input: String) {
        val target = prefs.toUrl(input)
        if (target.isEmpty()) return
        engine.load(target)
        nav.show(Screen.BROWSER)
    }

    fun reload() = engine.reload()
    fun goBack() = engine.goBack()
    fun goForward() = engine.goForward()

    /** Back inside the browser: leave full screen, then page history, then home. */
    fun back() {
        when {
            fullScreen -> engine.exitFullScreen()
            canGoBack -> engine.goBack()
            else -> nav.show(Screen.HOME)
        }
    }

    // --- Tabs ---

    val tabs: List<Tab> get() = engine.tabs
    val currentTabId: Int get() = tab.id

    /** New empty tab: the home screen with its search opens in it. */
    val incognito: Boolean get() = tab.incognito

    fun newTab() {
        engine.newTab()
        nav.show(Screen.HOME)
    }

    /** A new incognito tab, on the home screen to search or type an address. */
    fun newIncognitoTab() {
        engine.newTab(incognito = true)
        nav.show(Screen.HOME)
        toasts.show(R.string.tabs_incognito_toast)
    }

    /** Opens [input] in a new tab, incognito if the tab on screen is (a link from an incognito page stays private). */
    fun openInNewTab(input: String, incognito: Boolean = tab.incognito, quiet: Boolean = false) {
        val target = prefs.toUrl(input)
        if (target.isEmpty()) return
        // An empty tab on screen (a fresh start, a new tab) gives way to the new one.
        val empty = tab.takeIf { !it.hasPage }
        engine.newTab(target, incognito)
        if (empty != null && empty !== tab && tabs.size > 1) engine.closeTab(empty.id)
        nav.show(Screen.BROWSER)
        if (!quiet) toasts.show(if (incognito) R.string.tabs_opened_incognito else R.string.tabs_opened_new)
    }

    fun showTabs() {
        if (nav.overlay != Overlay.TABS) engine.captureThumbnail()
        nav.toggle(Overlay.TABS)
    }

    fun switchTab(id: Int) {
        engine.switchTo(id)
        nav.show(if (hasPage) Screen.BROWSER else Screen.HOME)
    }

    fun closeTab(id: Int) {
        engine.closeTab(id)
        // From the tab list it stays open (the focus moves to the next tab's ✕); leaving it with
        // Back goes home if there's no page (see HoltApp.back).
        if (!hasPage && nav.screen == Screen.BROWSER && nav.overlay != Overlay.TABS) nav.show(Screen.HOME)
    }

    /** Back on the home screen of an empty extra tab closes that tab. Returns true if it did. */
    fun closeEmptyTab(): Boolean {
        if (hasPage || tabs.size < 2) return false
        engine.closeTab(tab.id)
        nav.show(if (hasPage) Screen.BROWSER else Screen.HOME)
        return true
    }

    // --- Desktop / mobile site ---

    /** The tab on screen shows the desktop site. */
    val tabDesktop: Boolean get() = engine.isDesktop()

    fun toggleTabDesktop() {
        val next = !engine.isDesktop()
        engine.setTabDesktop(next)
        nav.overlay = Overlay.NONE
        toasts.show(if (next) R.string.menu_desktop_site else R.string.menu_mobile_site)
    }

    // --- Chrome or Firefox ---

    /**
     * The site on screen is told the browser is Chrome (see SiteAgents): what the tab does now,
     * which isn't always the site's setting (it keeps the browser it came with through redirects).
     */
    val tabChrome: Boolean get() = engine.isChrome()

    fun toggleTabChrome() {
        val host = hostOf(url)
        if (host.isBlank()) return
        val next = !tabChrome
        agents.set(host, next, tab.incognito)
        engine.setTabChrome(next)
        nav.overlay = Overlay.NONE
        toasts.show(if (next) R.string.site_agent_chrome_on else R.string.site_agent_firefox_on, host.removePrefix("www."))
    }

    // --- Cookies & site data ---

    fun clearSiteCookies(host: String) {
        if (host.isBlank()) return
        siteData.clear(host) {
            toasts.show(R.string.history_cookies_cleared, host.removePrefix("www."))
            if (hostOf(url) == host) engine.reload()
        }
    }

    fun clearAllCookies() {
        siteData.clearAll { toasts.show(R.string.history_all_cookies_cleared) }
    }
}
