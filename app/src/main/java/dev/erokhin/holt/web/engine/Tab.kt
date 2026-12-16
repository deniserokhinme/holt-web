package dev.erokhin.holt.web.engine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.mozilla.geckoview.GeckoSession

/**
 * One browser tab: a GeckoSession and what we know about its page.
 * The fields are Compose state, so the UI reads them directly and redraws when they change.
 */
class Tab internal constructor(
    val id: Int,
    internal val session: GeckoSession,
    /** Private browsing: no history, not kept for the next start, cookies gone when it closes. */
    val incognito: Boolean = false,
) {
    var url by mutableStateOf("")
        internal set
    var title by mutableStateOf("")
        internal set
    var progress by mutableIntStateOf(100)
        internal set
    var canGoBack by mutableStateOf(false)
        internal set
    var canGoForward by mutableStateOf(false)
        internal set
    var fullScreen by mutableStateOf(false)
        internal set

    /** A video on this page that another player app can open (found by [PageHelper]). */
    var video by mutableStateOf<FoundVideo?>(null)
        internal set

    /** This page has a video, even one only its own player can play (then an app may open the page). */
    var hasVideo by mutableStateOf(false)
        internal set

    // --- Saved session (see BrowserEngine.restoreTabs) ---

    /** Gecko's latest picture of the tab: its history and where it was on each page. */
    internal var state: GeckoSession.SessionState? = null

    /** Brought back from the last session but not loaded yet: loads when first shown. */
    internal var pendingRestore = false

    /** Desktop or mobile site for this tab; null = the default from settings. */
    var desktop by mutableStateOf<Boolean?>(null)
        internal set

    /** Small screenshot of the page for the tab list (taken after loads and when switching away). */
    var thumbnail by mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
        internal set

    /** Vertical scroll offset of the page (0 = at the top). Not observed by the UI. */
    var scrollY = 0
        internal set

    // --- Hang / crash detection (see BrowserEngine.recover) ---

    /** False between page start and the first paint or completed load. */
    internal var pageReady = true
    internal var slowScripts = 0
    internal var loadToken = 0
    internal var probeToken = 0
    internal var recovering = false

    /** A real page is open (not a blank or new tab). */
    val hasPage: Boolean get() = url.isNotBlank() && !url.startsWith("about:")
}

/**
 * A video's own address, which another app can play. [kind]: "hls" (.m3u8), "dash" (.mpd) or
 * "file" (.mp4 & co.). [page] is the page it was found on: some servers want it as the Referer.
 */
data class FoundVideo(val url: String, val kind: String, val title: String, val page: String) {
    /** A playlist describes the whole stream (all qualities): better than a single file. */
    val isPlaylist: Boolean get() = kind != "file"
}
