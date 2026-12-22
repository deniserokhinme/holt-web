package dev.erokhin.holt.web.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Screen { HOME, BROWSER, HISTORY, SETTINGS, DOWNLOADS }

/** Panels over the browser. Only one at a time. */
enum class Overlay { NONE, MENU, QUICK, POPUP, CONTEXT, ADDRESS, SITE, TABS }

/** A QR code on screen, e.g. a link to continue on the phone. [title] null: "Scan to open on your phone". */
data class QrRequest(val text: String, val title: String? = null, val note: String? = null)

/**
 * Where the user is: the screen, the panel over it, and the D-pad focus in the top bar.
 * [hasPage] tells whether there is a site to return to.
 */
class Navigator(private val hasPage: () -> Boolean) {
    var screen by mutableStateOf(Screen.HOME)
        private set
    private var returnTo = Screen.HOME

    var overlay by mutableStateOf(Overlay.NONE)

    /** The top bar has the D-pad focus (the cursor is hidden meanwhile). */
    var barFocus by mutableStateOf(false)

    /** The right-side panel shows likes instead of history. */
    var quickShowsLikes by mutableStateOf(false)

    /** History screen filter. */
    var historyLikesOnly by mutableStateOf(false)
    var settingsSection by mutableStateOf("search")

    /** Set by the Settings screen: a step Back takes there before leaving it (true if it took one). */
    var settingsBack: (() -> Boolean)? = null

    /** The address editor was opened from the home screen's search box (starts empty). */
    var addressFromHome by mutableStateOf(false)
        private set

    var qr by mutableStateOf<QrRequest?>(null)
    var showImagePicker by mutableStateOf(false)

    /** The license open over About (an id from the list there), or null. */
    var license by mutableStateOf<String?>(null)

    /** The Clear history window: how far back (from History and Settings → Sites & data). */
    var clearHistory by mutableStateOf(false)

    /** A link from another app (Holt Drop) waiting for "normal tab or incognito?". */
    var openLink by mutableStateOf<String?>(null)

    /** The intro cards, opened again from Settings → About (the first launch shows them anyway). */
    var tour by mutableStateOf(false)

    /** Which intro card is shown. */
    var tourPage by mutableStateOf(0)

    val browsing: Boolean get() = screen == Screen.BROWSER

    fun show(next: Screen) {
        if (next == Screen.HISTORY || next == Screen.SETTINGS || next == Screen.DOWNLOADS) {
            // From one of these to another, Back still goes where the first one was opened from
            // (remembering the other one would make Back go round between the two).
            if (screen == Screen.HOME || screen == Screen.BROWSER) returnTo = screen
        }
        overlay = Overlay.NONE
        barFocus = false
        clearHistory = false
        license = null
        screen = next
    }

    fun showHistory(likesOnly: Boolean = false) {
        historyLikesOnly = likesOnly
        show(Screen.HISTORY)
    }

    /** Opens Settings on [section], or on the one open last time. */
    fun showSettings(section: String? = null) {
        if (section != null) settingsSection = section
        show(Screen.SETTINGS)
    }

    fun showDownloads() = show(Screen.DOWNLOADS)

    /** Back from the history, settings and downloads screens. */
    fun leaveSecondary() {
        clearHistory = false
        screen = if (returnTo == Screen.BROWSER && !hasPage()) Screen.HOME else returnTo
    }

    /** Shows [panel] over the browser, or closes it if it's already open. */
    fun toggle(panel: Overlay) {
        if (overlay == panel) {
            overlay = Overlay.NONE
            return
        }
        barFocus = false
        if (screen != Screen.BROWSER) show(Screen.BROWSER)
        overlay = panel
    }

    fun close(panel: Overlay) {
        if (overlay == panel) overlay = Overlay.NONE
    }

    fun showQuick(likes: Boolean = false) {
        quickShowsLikes = likes
        toggle(Overlay.QUICK)
    }

    fun showQr(text: String, title: String? = null, note: String? = null) {
        qr = QrRequest(text, title, note)
    }

    // --- Top bar & address ---

    /** Bumped on every entry into the top bar, so the bar picks its button again. */
    var barFocusNonce by mutableIntStateOf(0)
        private set

    /** Where the cursor was when it went up into the bar: the nearest button gets the focus. */
    var barEntryX = Float.NEGATIVE_INFINITY
        private set

    /** Returns false when there's no bar to go to (another screen, full screen). */
    fun enterTopBar(fullScreen: Boolean, cursorX: Float = Float.NEGATIVE_INFINITY): Boolean {
        if (screen != Screen.BROWSER || fullScreen) return false
        overlay = Overlay.NONE
        barEntryX = cursorX
        barFocusNonce++
        barFocus = true
        return true
    }

    fun leaveTopBar() {
        barFocus = false
    }

    fun editAddress() {
        barFocus = false
        addressFromHome = false
        overlay = Overlay.ADDRESS
    }

    /** The home screen's search box: same editor and suggestions, but starting empty. */
    fun searchFromHome() {
        barFocus = false
        addressFromHome = true
        overlay = Overlay.ADDRESS
    }
}
