package dev.erokhin.holt.web.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Screen { HOME, BROWSER, HISTORY, SETTINGS, DOWNLOADS }

/** Panels over the browser. Only one at a time. */
enum class Overlay { NONE, MENU, QUICK, POPUP, CONTEXT, ADDRESS, SITE, TABS }

/**
 * What can be over the screen, in the stack ([Navigator.stack]): the top one has the keys and the
 * focus, Back takes it off, and the one under it gets its focus back where it was. Panels can lie
 * on each other (the site panel opened from the menu: Back goes back to the menu); the top bar is
 * one too (a panel opened from it: Back goes back to its button). Toasts and the download pill
 * aren't layers: they take no keys.
 */
sealed interface Layer {
    data class Panel(val id: Overlay) : Layer

    /** The D-pad focus in the top bar (the cursor is hidden meanwhile). */
    data object Bar : Layer

    /** Dialogs: they keep the remote inside until answered or closed. */
    sealed interface Dialog : Layer

    data class Qr(val request: QrRequest) : Dialog
    data object ImagePicker : Dialog
    data class License(val id: String) : Dialog
    data object ClearHistory : Dialog

    /** A link from another app (Holt Drop) waiting for "normal tab or incognito?". */
    data class OpenLink(val url: String) : Dialog

    /** A site stopped responding (see BrowserEngine.stall). */
    data object Stall : Dialog

    /** "What is this device?" (see Controllers.asking). */
    data object DeviceQuestion : Dialog

    /** An update to install (see Updater.dialog). */
    data object Update : Dialog

    /** The intro cards: on the first launch, and from Settings → About. */
    data object Welcome : Dialog
}

/** A QR code on screen, e.g. a link to continue on the phone. [title] null: "Scan to open on your phone". */
data class QrRequest(val text: String, val title: String? = null, val note: String? = null)

/**
 * Where the user is: the screen, and the [stack] of layers over it (panels, the top bar, dialogs).
 * [hasPage] tells whether there is a site to return to.
 */
class Navigator(private val hasPage: () -> Boolean) {
    var screen by mutableStateOf(Screen.HOME)
        private set
    private var returnTo = Screen.HOME

    /** What's over the screen, bottom to top; empty: the screen itself has the keys. */
    var stack by mutableStateOf<List<Layer>>(emptyList())
        private set

    /** The layer with the keys and the focus; null: the screen. */
    val top: Layer? get() = stack.lastOrNull()

    /**
     * Puts [layer] on top (one of its kind: an earlier one is taken out first). A panel or the bar
     * goes under the dialogs: they're drawn over the panels, and keep the keys till answered (a
     * remote button opening the menu over a QR code doesn't hide the menu under it).
     */
    fun push(layer: Layer) {
        val rest = stack.filterNot { same(it, layer) }
        val at = if (layer is Layer.Dialog) rest.size else rest.indexOfFirst { it is Layer.Dialog }.takeIf { it >= 0 } ?: rest.size
        stack = rest.subList(0, at) + layer + rest.subList(at, rest.size)
    }

    /** Takes [layer] (one of its kind) out, wherever it is. */
    fun remove(layer: Layer) {
        if (stack.any { same(it, layer) }) stack = stack.filterNot { same(it, layer) }
    }

    /** Takes out every layer [which] says. */
    fun removeAll(which: (Layer) -> Boolean) {
        if (stack.any(which)) stack = stack.filterNot(which)
    }

    /** [layer] shown or not, for a dialog whose state lives elsewhere (the engine, Controllers, Updater). */
    fun shown(layer: Layer, on: Boolean) = if (on) {
        if (stack.none { same(it, layer) }) push(layer) else Unit
    } else {
        remove(layer)
    }

    inline fun <reified T : Layer> find(): T? = stack.lastOrNull { it is T } as T?

    /** A dialog is open. */
    val dialog: Boolean get() = stack.any { it is Layer.Dialog }

    /** The address editor is open (maybe under a dialog): letters and digits are for it. */
    val typing: Boolean get() = Layer.Panel(Overlay.ADDRESS) in stack

    /** The page has the keys: nothing over it but an add-on's popup (which the cursor drives too). */
    val pageHasKeys: Boolean get() = browsing && (top == null || top == Layer.Panel(Overlay.POPUP))

    private fun same(a: Layer, b: Layer) = a::class == b::class && (a !is Layer.Panel || a == b)

    /**
     * The top-most panel (NONE: none). Setting one puts it on top (over the panel or the bar it was
     * opened from); setting NONE closes every panel and the top bar: what they were for is done.
     */
    var overlay: Overlay
        get() = (stack.lastOrNull { it is Layer.Panel } as Layer.Panel?)?.id ?: Overlay.NONE
        set(value) = if (value == Overlay.NONE) removeAll { it is Layer.Panel || it == Layer.Bar } else push(Layer.Panel(value))

    /** The top bar has the D-pad focus (the cursor is hidden meanwhile). False takes the bar away. */
    var barFocus: Boolean
        get() = top == Layer.Bar
        set(value) = if (value) push(Layer.Bar) else remove(Layer.Bar)

    /** The top bar is in the stack (it may be under a panel opened from it): its buttons can keep the focus. */
    val barOpen: Boolean get() = Layer.Bar in stack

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

    var qr: QrRequest?
        get() = find<Layer.Qr>()?.request
        set(value) = if (value == null) remove(Layer.Qr(QrRequest(""))) else push(Layer.Qr(value))

    var showImagePicker: Boolean
        get() = Layer.ImagePicker in stack
        set(value) = shown(Layer.ImagePicker, value)

    /** The license open over About (an id from the list there), or null. */
    var license: String?
        get() = find<Layer.License>()?.id
        set(value) = if (value == null) remove(Layer.License("")) else push(Layer.License(value))

    /** The Clear history window: how far back (from History and Settings → Sites & data). */
    var clearHistory: Boolean
        get() = Layer.ClearHistory in stack
        set(value) = shown(Layer.ClearHistory, value)

    /** A link from another app (Holt Drop) waiting for "normal tab or incognito?". */
    var openLink: String?
        get() = find<Layer.OpenLink>()?.url
        set(value) = if (value == null) remove(Layer.OpenLink("")) else push(Layer.OpenLink(value))

    /** The intro cards are open (on the first launch, or from Settings → About). */
    var tour: Boolean
        get() = Layer.Welcome in stack
        set(value) = shown(Layer.Welcome, value)

    /** Which intro card is shown. */
    var tourPage by mutableStateOf(0)

    val browsing: Boolean get() = screen == Screen.BROWSER

    fun show(next: Screen) {
        if (next == Screen.HISTORY || next == Screen.SETTINGS || next == Screen.DOWNLOADS) {
            // From one of these to another, Back still goes where the first one was opened from
            // (remembering the other one would make Back go round between the two).
            if (screen == Screen.HOME || screen == Screen.BROWSER) returnTo = screen
        }
        // Panels and the bar belong to the browser, the license and Clear history to their screens.
        removeAll { it is Layer.Panel || it == Layer.Bar || it is Layer.License || it == Layer.ClearHistory }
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
        // As in show(): the license and Clear history belong to the screen left.
        removeAll { it is Layer.License || it == Layer.ClearHistory }
        screen = if (returnTo == Screen.BROWSER && !hasPage()) Screen.HOME else returnTo
    }

    /** Shows [panel] over the browser (over the panel or bar it's opened from), or closes it if it's on top. */
    fun toggle(panel: Overlay) {
        if (top == Layer.Panel(panel)) {
            close(panel)
            return
        }
        if (screen != Screen.BROWSER) show(Screen.BROWSER)
        overlay = panel
    }

    /** Closes [panel]: what was under it gets the keys back. */
    fun close(panel: Overlay) = remove(Layer.Panel(panel))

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
        push(Layer.Bar)
        return true
    }

    fun leaveTopBar() = remove(Layer.Bar)

    /** The address editor, over the bar or the panel it was opened from (Back goes back there). */
    fun editAddress() {
        addressFromHome = false
        overlay = Overlay.ADDRESS
    }

    /** The home screen's search box: same editor and suggestions, but starting empty. */
    fun searchFromHome() {
        addressFromHome = true
        overlay = Overlay.ADDRESS
    }
}
