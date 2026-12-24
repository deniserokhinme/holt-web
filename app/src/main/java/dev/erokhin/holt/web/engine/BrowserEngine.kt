package dev.erokhin.holt.web.engine

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import dev.erokhin.holt.web.data.SiteAgents
import dev.erokhin.holt.web.util.hostOf
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.SlowScriptResponse
import org.mozilla.geckoview.WebResponse

/**
 * The browser itself: tabs (GeckoSessions) shown one at a time in a single GeckoView.
 *
 * Page state lives in each [Tab] as Compose state. What needs a reaction from the app
 * (history, add-on links, the long-press menu) is reported through [events].
 */
class BrowserEngine(context: Context) {

    interface Events {
        /** A tab went to a new address. */
        fun onVisit(tab: Tab, url: String) {}

        /** Another tab is on screen now. */
        fun onTabSwitched(tab: Tab) {}

        /** A tab's page title arrived. */
        fun onTitle(tab: Tab, title: String) {}

        /** The page tried to download a Firefox add-on (.xpi). */
        fun onExtensionLink(url: String) {}

        /** A file the engine doesn't show itself (an APK, an archive, …): [response] streams it. */
        fun onDownload(tab: Tab, response: WebResponse) {}

        /** Long press (held OK) on the page on screen: the link / image under the cursor. */
        fun onContextMenu(element: GeckoSession.ContentDelegate.ContextElement) {}

        /** Text got selected on the page on screen (or a field offers paste); null when it went away. */
        fun onSelection(selection: GeckoSession.SelectionActionDelegate.Selection?) {}

        /** A tab's session was created (add-ons and the helper attach to it). */
        fun onSessionCreated(session: GeckoSession) {}

        /** A fresh screenshot of a tab's page (already scaled down). */
        fun onThumbnail(tab: Tab, bitmap: android.graphics.Bitmap) {}

        /** The page on screen crashed, or froze and the user chose to leave it; it was replaced by an empty tab. */
        fun onContentFailed(url: String, crashed: Boolean) {}

        /** Tabs or their pages changed: worth saving the session soon. */
        fun onTabsChanged() {}
    }

    var events: Events = object : Events {}

    val runtime: GeckoRuntime = GeckoRuntimes.obtain(context)

    private val _tabs = mutableStateListOf<Tab>()
    val tabs: List<Tab> get() = _tabs
    private var nextId = 1

    /** Desktop sites unless a tab asked otherwise (Settings → Sites). Declared before the first tab. */
    private var desktopByDefault by mutableStateOf(true)

    /** The site (host) is told the browser is Chrome (Site settings; see SiteAgents). */
    var chromeFor: (host: String, incognito: Boolean) -> Boolean = { _, _ -> false }

    /** The stable Chrome of today (counted from its release schedule). */
    private val chromeMajor: Int get() = SiteAgents.chromeMajorAt(System.currentTimeMillis())

    var current: Tab by mutableStateOf(createTab())
        private set
    val session: GeckoSession get() = current.session

    val view: GeckoView = GeckoView(context).apply { setSession(current.session) }

    init {
        _tabs += current
        markActive(current.session, true)
    }

    /**
     * Tells add-ons which tab is on screen (tabs.query({active: true}), the tab of a toolbar button click).
     * Without it they see no active tab: Bitwarden's button then fails with "nativeTab is null".
     */
    private fun markActive(session: GeckoSession, active: Boolean) {
        runCatching { runtime.webExtensionController.setTabActive(session, active) }
    }

    // --- Tabs ---

    /**
     * Opens a new tab (blank when [url] is null) next to the current one and shows it. An
     * [incognito] tab keeps no history, cookies or cache once the last incognito tab closes.
     */
    fun newTab(url: String? = null, incognito: Boolean = false): Tab {
        val tab = createTab(incognito)
        _tabs.add(_tabs.indexOf(current) + 1, tab)
        switchTo(tab.id)
        if (!url.isNullOrBlank()) {
            setAgent(tab, url)
            tab.session.loadUri(url)
        }
        events.onTabsChanged()
        return tab
    }

    fun switchTo(id: Int) {
        val tab = _tabs.firstOrNull { it.id == id } ?: return
        if (tab === current) return
        captureThumbnail()
        current.session.setActive(false)
        markActive(current.session, false)
        view.releaseSession()
        current = tab
        view.setSession(tab.session)
        tab.session.setActive(true)
        markActive(tab.session, true)
        loadIfRestored(tab)
        events.onTabSwitched(tab)
        events.onTabsChanged()
    }

    /** Closes a tab; the last tab is never closed, only emptied. */
    fun closeTab(id: Int) {
        val tab = _tabs.firstOrNull { it.id == id } ?: return
        if (_tabs.size == 1 && tab.incognito) {
            // The last tab is incognito: a normal empty one takes its place.
            val fresh = createTab()
            _tabs.add(fresh)
            switchTo(fresh.id)
            _tabs.remove(tab)
            tab.session.close()
            events.onTabsChanged()
            return
        }
        if (_tabs.size == 1) {
            tab.session.loadUri("about:blank")
            tab.url = ""
            tab.title = ""
            tab.thumbnail = null
            return
        }
        val index = _tabs.indexOf(tab)
        if (tab === current) switchTo(_tabs[if (index > 0) index - 1 else 1].id)
        _tabs.remove(tab)
        tab.session.close()
        events.onTabsChanged()
    }

    // --- Last session ---

    /** What a tab looked like when the app was last used. */
    class SavedTab(val url: String, val title: String, val desktop: Boolean?, val state: String?)

    /** Tabs with a page (empty and incognito ones aren't kept) and which of them is on screen. */
    fun savedTabs(): Pair<List<SavedTab>, Int> {
        val kept = _tabs.filter { it.hasPage && !it.incognito }
        val tabs = kept.map { SavedTab(it.url, it.title, it.desktop, it.state?.toString()) }
        return tabs to kept.indexOf(current).coerceAtLeast(0)
    }

    /**
     * Brings back the last session's tabs in place of the empty start tab. Only the one on screen
     * loads now; the others load when first switched to.
     */
    fun restoreTabs(saved: List<SavedTab>, currentIndex: Int) {
        if (saved.isEmpty()) return
        val blank = current
        val restored = saved.map { s ->
            createTab().also { tab ->
                tab.url = s.url
                tab.title = s.title
                tab.desktop = s.desktop
                s.desktop?.let { applyMode(tab, it) }
                setAgent(tab, s.url)
                tab.state = s.state?.let { runCatching { GeckoSession.SessionState.fromString(it) }.getOrNull() }
                tab.pendingRestore = true
            }
        }
        _tabs.addAll(restored)
        switchTo(restored[currentIndex.coerceIn(0, restored.lastIndex)].id)
        // The others wait in the background until first shown (see loadIfRestored).
        restored.forEach { if (it !== current) it.session.setActive(false) }
        if (!blank.hasPage && blank !== current) {
            _tabs.remove(blank)
            blank.session.close()
        }
    }

    /** A tab from the last session is shown for the first time: load its pages. */
    private fun loadIfRestored(tab: Tab) {
        if (!tab.pendingRestore) return
        tab.pendingRestore = false
        val state = tab.state
        if (state != null) tab.session.restoreState(state) else tab.session.loadUri(tab.url)
    }

    // --- Thumbnails for the tab list ---

    /**
     * Width / height of the page area, i.e. of the screenshots. Cards showing them use this shape,
     * so a screenshot fits whole (it can only cover what's on screen, never more of the page).
     */
    val pageAspect: Float
        get() = if (view.width > 0 && view.height > 0) view.width.toFloat() / view.height else 2f

    /** Takes a small screenshot of the page on screen for the tab list. */
    fun captureThumbnail(tab: Tab = current) {
        if (tab !== current || !tab.hasPage || tab.recovering) return
        val result = runCatching { view.capturePixels() }.getOrNull() ?: return
        result.accept({ bitmap ->
            if (bitmap == null || tab !in _tabs) return@accept
            val width = minOf(THUMB_WIDTH, bitmap.width)
            val height = (bitmap.height * width / bitmap.width.toFloat()).toInt().coerceAtLeast(1)
            val small = android.graphics.Bitmap.createScaledBitmap(bitmap, width, height, true)
            if (small !== bitmap) bitmap.recycle()
            tab.thumbnail = small.asImageBitmap()
            events.onThumbnail(tab, small)
        }, { })
    }

    // --- Page ---

    fun load(url: String) {
        if (url.isBlank()) return
        setAgent(current, url)
        session.loadUri(url)
    }

    fun goBack() = session.goBack()
    fun goForward() = session.goForward()
    fun reload() = session.reload()
    fun exitFullScreen() = session.exitFullScreen()

    // --- Desktop / mobile site ---

    fun isDesktop(tab: Tab = current) = tab.desktop ?: desktopByDefault

    /** Default for tabs that didn't choose themselves. */
    fun setDefaultDesktop(desktop: Boolean) {
        desktopByDefault = desktop
        _tabs.filter { it.desktop == null }.forEach { applyMode(it, desktop) }
        if (current.desktop == null && current.hasPage) session.reload()
    }

    /** "Request desktop / mobile site" for the tab on screen only. */
    fun setTabDesktop(desktop: Boolean) {
        current.desktop = desktop
        applyMode(current, desktop)
        if (current.hasPage) session.reload()
        events.onTabsChanged()
    }

    // --- Chrome or Firefox (Site settings) ---

    /** The User Agent [tab] gives [url]'s site: null for our own (Firefox), or Chrome's. */
    private fun agentFor(tab: Tab, url: String, desktop: Boolean = isDesktop(tab)): String? =
        if (chromeFor(hostOf(url), tab.incognito)) SiteAgents.chrome(desktop, chromeMajor) else null

    /** Sets [tab]'s User Agent for [url]; returns true if it changed. */
    private fun setAgent(tab: Tab, url: String): Boolean {
        val want = agentFor(tab, url)
        if (tab.session.settings.userAgentOverride == want) return false
        tab.session.settings.userAgentOverride = want
        return true
    }

    /** The tab on screen tells sites it's Chrome (what it does, not the site's setting). */
    fun isChrome(tab: Tab = current): Boolean = tab.session.settings.userAgentOverride != null

    /**
     * The tab on screen becomes [chrome] or Firefox: the page loads again as that, past the cache
     * (a page kept from before would still be the one made for the other browser).
     */
    fun setTabChrome(chrome: Boolean) {
        val want = if (chrome) SiteAgents.chrome(isDesktop(), chromeMajor) else null
        if (current.session.settings.userAgentOverride == want) return
        current.session.settings.userAgentOverride = want
        if (current.hasPage) session.reload(GeckoSession.LOAD_FLAGS_BYPASS_CACHE)
    }

    fun close() {
        _tabs.forEach { it.session.close() }
    }


    // --- Crashed and frozen pages ---

    /**
     * Replaces a crashed or stuck content process with a blank tab.
     * Coming back must not reopen the same frozen page.
     */
    fun recover(tab: Tab, url: String, crashed: Boolean = false, reload: Boolean = false) {
        if (stall?.tab === tab) dropStall(SlowScriptResponse.STOP)
        if (tab.recovering || tab !in _tabs) return
        if (url.isBlank() || url.startsWith("about:")) {
            tab.pageReady = true
            return
        }
        tab.recovering = true
        tab.loadToken++
        tab.probeToken++
        val replacement = createTab(tab.incognito)
        // The same site as before: desktop or mobile, and the same browser (Site settings).
        replacement.desktop = tab.desktop
        tab.desktop?.let { applyMode(replacement, it) }
        replacement.session.settings.userAgentOverride = tab.session.settings.userAgentOverride
        _tabs[_tabs.indexOf(tab)] = replacement
        val visible = tab === current
        runCatching { tab.session.close() }
        if (visible) {
            runCatching { view.releaseSession() }
            current = replacement
            view.setSession(replacement.session)
            replacement.session.setActive(true)
            markActive(replacement.session, true)
            events.onTabSwitched(replacement)
            // "Refresh" opens the same address again in a fresh content process; otherwise go home.
            if (reload) replacement.session.loadUri(url) else events.onContentFailed(url, crashed)
        } else if (reload) {
            replacement.session.loadUri(url)
        }
    }

    /**
     * A page that looks frozen (nothing painted for a while, or a script that won't finish).
     * The user decides: wait some more, or close it and go home. [script] is Gecko's pending
     * slow-script question, answered with the choice.
     */
    class Stall(val tab: Tab, val url: String, internal val script: GeckoResult<SlowScriptResponse>?)

    private var stallState by mutableStateOf<Stall?>(null)

    var stall: Stall?
        get() = stallState
        private set(value) {
            stallState = value
            onStall(value != null)
        }

    /** The stall question came up (true) or went (false). */
    var onStall: (Boolean) -> Unit = {}

    /** "Wait": give the page more time; if it's still stuck after that, the question comes back. */
    fun keepWaiting() {
        val s = stall ?: return
        stall = null
        when {
            s.script != null -> s.script.complete(SlowScriptResponse.CONTINUE)
            !s.tab.pageReady -> armLoadTimer(s.tab, s.url)
            // A loaded page that stopped answering: ask it again after a while.
            else -> view.postDelayed({ if (s.tab === current && stall == null) probe(s.tab) }, LOAD_TIMEOUT_MS)
        }
    }

    /** "Refresh": throw the frozen page away and load its address again. */
    fun reloadStalled() {
        val s = stall ?: return
        recover(s.tab, s.url, reload = true)
    }

    /** "Go home": close the frozen page. */
    fun leaveStalled() {
        val s = stall ?: return
        recover(s.tab, s.url)
    }

    private fun dropStall(answer: SlowScriptResponse) {
        val s = stall ?: return
        stall = null
        s.script?.complete(answer)
    }

    /** A page looks stuck: ask about the one on screen, quietly replace one in the background. */
    private fun onStuck(tab: Tab, url: String, script: GeckoResult<SlowScriptResponse>? = null) {
        if (tab.recovering || tab !in _tabs) {
            script?.complete(SlowScriptResponse.STOP)
            return
        }
        if (tab !== current) {
            script?.complete(SlowScriptResponse.STOP)
            recover(tab, url)
            return
        }
        if (stall != null) {
            // Already asking; a second slow script just waits for the same answer.
            script?.complete(SlowScriptResponse.CONTINUE)
            return
        }
        stall = Stall(tab, url, script)
    }

    /** Nothing painted for [LOAD_TIMEOUT_MS] after this point means the page is stuck, not slow. */
    private fun armLoadTimer(tab: Tab, url: String) {
        val token = ++tab.loadToken
        view.postDelayed({
            if (token == tab.loadToken && !tab.pageReady) onStuck(tab, tab.url.ifBlank { url })
        }, LOAD_TIMEOUT_MS)
    }

    /** The page came to life while we were asking: nothing to ask anymore. */
    private fun onAlive(tab: Tab) {
        val s = stall ?: return
        if (s.tab === tab && s.script == null) stall = null
    }

    /**
     * The app goes to the background: forget any probe in flight, and let the page on screen rest
     * (no drawing, throttled timers) while another app is on the TV. A playing video or music
     * goes on (it can be stopped from the page).
     */
    fun onHostPause() {
        current.probeToken++
        runCatching { current.session.setActive(false) }
    }

    /** Back in the foreground: wake the page on screen and make sure it still answers. */
    fun onHostResume() {
        val tab = current
        runCatching { tab.session.setActive(true) }
        if (tab.recovering || !tab.hasPage || stall != null) return
        probe(tab)
    }

    /**
     * Asks the content process a trivial question. No answer within [PROBE_TIMEOUT_MS] means the
     * page is frozen: ask the user what to do (never close it on our own).
     */
    private fun probe(tab: Tab) {
        val url = tab.url
        val token = ++tab.probeToken
        val result = runCatching { tab.session.containsFormData() }.getOrNull()
        if (result == null) {
            onStuck(tab, url)
            return
        }
        result.accept(
            { if (token == tab.probeToken) tab.probeToken++ },
            { view.post { if (token == tab.probeToken) onStuck(tab, url) } },
        )
        view.postDelayed({
            if (token == tab.probeToken && tab === current) onStuck(tab, url)
        }, PROBE_TIMEOUT_MS)
    }

    // --- Sessions ---

    private fun createTab(incognito: Boolean = false): Tab {
        val session = GeckoSession(settingsFor(desktopByDefault, incognito))
        val tab = Tab(nextId++, session, incognito)
        session.navigationDelegate = NavigationDelegate(tab)
        session.contentDelegate = ContentDelegate(tab)
        session.selectionActionDelegate = SelectionDelegate(tab)
        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                tab.pageReady = false
                if (stall?.tab === tab) dropStall(SlowScriptResponse.STOP)
                armLoadTimer(tab, url)
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                tab.pageReady = true
                tab.loadToken++
                onAlive(tab)
                // Give late images a moment, then remember how the page looks.
                view.postDelayed({ captureThumbnail(tab) }, THUMB_DELAY_MS)
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                tab.progress = progress
            }

            override fun onSessionStateChange(session: GeckoSession, sessionState: GeckoSession.SessionState) {
                tab.state = sessionState
                events.onTabsChanged()
            }
        }
        session.scrollDelegate = object : GeckoSession.ScrollDelegate {
            override fun onScrollChanged(session: GeckoSession, scrollX: Int, scrollY: Int) {
                tab.scrollY = scrollY
            }
        }
        session.open(runtime)
        events.onSessionCreated(session)
        return tab
    }

    private fun isOnScreen(tab: Tab): Boolean = _tabs.isNotEmpty() && tab === current

    private inner class NavigationDelegate(private val tab: Tab) : GeckoSession.NavigationDelegate {
        override fun onLocationChange(
            session: GeckoSession,
            url: String?,
            perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
            hasUserGesture: Boolean,
        ) {
            // Another page: its video (if any) is still to be found.
            if ((url ?: "").substringBefore('#') != tab.url.substringBefore('#')) {
                tab.video = null
                tab.hasVideo = false
            }
            tab.url = url ?: ""
            tab.scrollY = 0
            events.onVisit(tab, tab.url)
        }

        override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
            tab.canGoBack = canGoBack
        }

        override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
            tab.canGoForward = canGoForward
        }

        override fun onLoadRequest(
            session: GeckoSession,
            request: GeckoSession.NavigationDelegate.LoadRequest,
        ): GeckoResult<AllowOrDeny>? {
            if (isExtensionUrl(request.uri)) {
                events.onExtensionLink(request.uri)
                return GeckoResult.deny()
            }
            // The tab keeps the browser it has (Site settings): redirects, forms and the site's own
            // pages go on as they began, so a sign-in isn't Chrome one moment and Firefox the next.
            // A link clicked to another site told another browser starts again as that one (the
            // User Agent goes with the request); so does a redirect to a site told Chrome (a short
            // link, a link from a letter), but not away from Chrome (a sign-in at Google and back).
            // Our own loads (address, bookmarks) set it before. A form sent to another site by a
            // click is sent again without its data: Gecko doesn't say it's a form, and it's rare.
            if (request.target == GeckoSession.NavigationDelegate.TARGET_WINDOW_CURRENT &&
                !request.isDirectNavigation && request.uri.startsWith("http") &&
                ((request.hasUserGesture && !request.isRedirect &&
                    SiteAgents.siteOf(hostOf(request.uri)) != SiteAgents.siteOf(hostOf(tab.url))) ||
                    // (Not checked against the tab's site: x.com → t.co → x.com is back where it was.)
                    (request.isRedirect && chromeFor(hostOf(request.uri), tab.incognito))) &&
                setAgent(tab, request.uri)
            ) {
                view.post { tab.session.loadUri(request.uri) }
                return GeckoResult.deny()
            }
            return null
        }

        // target=_blank links and window.open: a new tab, like a normal browser (incognito stays incognito).
        override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
            view.post { newTab(uri, tab.incognito) }
            return null
        }
    }

    private inner class ContentDelegate(private val tab: Tab) : GeckoSession.ContentDelegate {
        override fun onTitleChange(session: GeckoSession, title: String?) {
            tab.title = title ?: ""
            events.onTitle(tab, tab.title)
        }

        override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
            tab.fullScreen = fullScreen
        }

        override fun onContextMenu(
            session: GeckoSession,
            screenX: Int,
            screenY: Int,
            element: GeckoSession.ContentDelegate.ContextElement,
        ) {
            if (isOnScreen(tab)) events.onContextMenu(element)
        }

        override fun onCloseRequest(session: GeckoSession) {
            view.post { closeTab(tab.id) }
        }

        override fun onCrash(session: GeckoSession) {
            view.post { recover(tab, tab.url, crashed = true) }
        }

        override fun onKill(session: GeckoSession) {
            view.post { recover(tab, tab.url, crashed = true) }
        }

        override fun onFirstContentfulPaint(session: GeckoSession) {
            tab.pageReady = true
            onAlive(tab)
        }

        override fun onSlowScript(session: GeckoSession, scriptFileName: String): GeckoResult<SlowScriptResponse> {
            val answer = GeckoResult<SlowScriptResponse>()
            view.post { onStuck(tab, tab.url, answer) }
            return answer
        }

        override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
            val type = response.headers.entries
                .firstOrNull { it.key.equals("content-type", ignoreCase = true) }?.value ?: ""
            if (type.contains("x-xpinstall") || isExtensionUrl(response.uri)) {
                events.onExtensionLink(response.uri)
            } else {
                events.onDownload(tab, response)
            }
        }
    }

    /** Our own selection handling: the stock floating toolbar is unusable with a remote. */
    private inner class SelectionDelegate(private val tab: Tab) : GeckoSession.SelectionActionDelegate {
        override fun onShowActionRequest(session: GeckoSession, selection: GeckoSession.SelectionActionDelegate.Selection) {
            if (isOnScreen(tab)) events.onSelection(selection)
        }

        override fun onHideAction(session: GeckoSession, reason: Int) {
            if (isOnScreen(tab)) events.onSelection(null)
        }
    }

    private fun applyMode(tab: Tab, desktop: Boolean) {
        tab.session.settings.userAgentMode = userAgentMode(desktop)
        tab.session.settings.viewportMode = viewportMode(desktop)
        // A tab told it's Chrome: Chrome for computers or phones, as the tab is now.
        if (tab.session.settings.userAgentOverride != null) {
            tab.session.settings.userAgentOverride = SiteAgents.chrome(desktop, chromeMajor)
        }
    }

    private companion object {
        const val LOAD_TIMEOUT_MS = 15_000L
        const val PROBE_TIMEOUT_MS = 8_000L
        const val THUMB_WIDTH = 480
        const val THUMB_DELAY_MS = 1_500L

        fun userAgentMode(desktop: Boolean) =
            if (desktop) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP else GeckoSessionSettings.USER_AGENT_MODE_MOBILE

        fun viewportMode(desktop: Boolean) =
            if (desktop) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP else GeckoSessionSettings.VIEWPORT_MODE_MOBILE

        fun settingsFor(desktop: Boolean, incognito: Boolean = false): GeckoSessionSettings =
            GeckoSessionSettings.Builder()
                .userAgentMode(userAgentMode(desktop))
                .viewportMode(viewportMode(desktop))
                .usePrivateMode(incognito)
                .build()

        fun isExtensionUrl(uri: String): Boolean {
            val path = uri.substringBefore('?').lowercase()
            return path.endsWith(".xpi") ||
                (uri.contains("addons.mozilla.org") && uri.contains("/downloads/file/"))
        }
    }
}
