package dev.erokhin.holt.web.state

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.erokhin.holt.web.data.SiteZooms
import dev.erokhin.holt.web.engine.BrowserEngine
import dev.erokhin.holt.web.engine.PageHelper
import dev.erokhin.holt.web.engine.copySelection
import dev.erokhin.holt.web.engine.typeText
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.util.Clip
import dev.erokhin.holt.web.util.OK_KEYS
import dev.erokhin.holt.web.util.hostOf
import org.mozilla.geckoview.GeckoSession
import kotlin.math.roundToInt

/**
 * What the remote does to the page itself: the long-press menu (links, images, selected text,
 * paste), selecting text with the cursor, the clipboard and page zoom.
 */
class PageTools(
    private val engine: BrowserEngine,
    private val helper: PageHelper,
    private val nav: Navigator,
    private val toasts: Toaster,
    private val zooms: SiteZooms,
    private val closePopup: () -> Unit,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val context get() = engine.view.context

    // --- Long-press menu ---

    /** What was under the cursor when OK was held (link / image). */
    var contextElement by mutableStateOf<GeckoSession.ContentDelegate.ContextElement?>(null)
        private set

    /**
     * What the page offered on the last long press: selected text and/or a field to paste into.
     * Snapshots, because the page loses focus (and its selection) once our menu takes over.
     */
    var selectedText by mutableStateOf<String?>(null)
        private set
    var canPaste by mutableStateOf(false)
        private set

    private val longPress = LongPress(SystemClock::uptimeMillis)

    /** The open menu is the page's own, opened after the long press (nothing came from the page). */
    private var pageMenu = false

    /** The menu was opened and not closed by [closeMenu] (something else may have replaced it). */
    private var menuShown = false

    /** A dialog that isn't a panel is up ("What is this device?", a QR code, …): no menu over it. */
    var busy: () -> Boolean = { false }

    /** OK went down: an earlier long press is over (and the menu isn't open: OK reached the page). */
    fun onPress() {
        menuShown = false
        handler.removeCallbacks(menuSoon)
        longPress.press()
    }

    /** OK went up. */
    fun onRelease() = longPress.up()

    /**
     * OK has been held on the page long enough to count as a long press: the menu opens a moment
     * later, OK still held (like a long tap on a phone), once the page had time to say what's
     * under the cursor. Letting OK go then does nothing more.
     */
    fun onLongPress() {
        longPress.held()
        handler.removeCallbacks(menuSoon)
        handler.postDelayed(menuSoon, MENU_AFTER_MS)
    }

    private val menuSoon = Runnable { afterLongPress() }

    /**
     * Another button went down (Back, a tab, …) before the menu opened: the user moved on, so the
     * long press opens nothing. Right away, not once the next page commits (slow on a TV).
     */
    fun cancelPendingMenu() {
        if (menuShown) return
        handler.removeCallbacks(menuSoon)
        longPress.forget()
    }

    /**
     * The long press went on a moment. If the page didn't open the menu for a link, an image or a
     * field, it opens anyway: for the page itself, with its modes. Not over something else that
     * came up meanwhile (the top bar, a panel). Once only per long press.
     */
    private fun afterLongPress() {
        if (!longPress.released()) return
        if (nav.overlay != Overlay.NONE || nav.barFocus || busy()) return
        contextElement = null
        selectedText = null
        canPaste = false
        openMenu(page = true)
    }

    fun onContextMenu(element: GeckoSession.ContentDelegate.ContextElement) {
        if (element.linkUri.isNullOrBlank() && element.srcUri.isNullOrBlank()) return
        // A long press (or a mouse's right click), not a late one after the menu closed.
        noticeClosed()
        if (!longPress.contextMenuWelcome || !canTakeOver()) return
        contextElement = element
        selectedText = null
        canPaste = false
        openMenu()
    }

    fun onSelection(sel: GeckoSession.SelectionActionDelegate.Selection?) {
        // While a menu for something is open keep what we captured; the page's selection goes
        // away on blur. The page's own menu gives way: the field's answer came late.
        noticeClosed()
        if (sel == null || !longPress.forLongPress || !canTakeOver()) return
        val editable = sel.isActionAvailable(GeckoSession.SelectionActionDelegate.ACTION_PASTE) ||
            (sel.flags and GeckoSession.SelectionActionDelegate.FLAG_IS_EDITABLE) != 0
        // Plain text: the menu comes after the long press (afterLongPress); Select text is in it.
        if (editable) {
            contextElement = null
            selectedText = sel.text.takeIf { it.isNotBlank() }
            canPaste = true
            openMenu()
        }
    }

    /**
     * The menu went away without [closeMenu] (another panel took its place, maybe long ago): its
     * long press is over. Not "just closed": a mouse's right click now is welcome.
     */
    private fun noticeClosed() {
        if (!menuShown || nav.overlay == Overlay.CONTEXT) return
        menuShown = false
        pageMenu = false
        contextElement = null
        selectedText = null
        canPaste = false
        longPress.forget()
    }

    /** The page's answer may open the menu: nothing is over the page, or just the page's own menu. */
    private fun canTakeOver(): Boolean = !busy() && when (nav.overlay) {
        Overlay.NONE, Overlay.POPUP -> !nav.barFocus
        Overlay.CONTEXT -> pageMenu
        else -> false
    }

    fun closeMenu() {
        contextElement = null
        selectedText = null
        canPaste = false
        pageMenu = false
        menuShown = false
        longPress.closed()
        nav.close(Overlay.CONTEXT)
    }

    private fun openMenu(page: Boolean = false) {
        if (!nav.browsing) return
        longPress.answered()
        pageMenu = page
        menuShown = true
        if (nav.overlay == Overlay.POPUP) closePopup()
        nav.overlay = Overlay.CONTEXT
    }

    private fun showSelectedText(text: String) {
        if (text.isEmpty()) {
            toasts.show(R.string.page_nothing_selected)
            return
        }
        if (nav.overlay != Overlay.NONE) return
        contextElement = null
        canPaste = false
        selectedText = text
        openMenu()
    }

    // --- Selecting text with the cursor (positions in GeckoView coordinates) ---

    /** Starts selecting from the long-pressed word. Returns false when the page can't do it. */
    fun beginSelection(viewX: Float, viewY: Float): Boolean = helper.beginSelection(viewX, viewY)

    fun extendSelection(viewX: Float, viewY: Float) = helper.extendSelection(viewX, viewY)

    /** Finished: the text comes back from the page, then the menu opens with it. */
    fun finishSelection() {
        if (helper.finishSelection()) return
        // No helper on this page: whatever the page has selected, via the clipboard.
        engine.copySelection()
        handler.postDelayed({ clipboardText()?.trim()?.let(::showSelectedText) }, 250)
    }

    fun cancelSelection() = helper.cancelSelection()

    // --- Clipboard ---

    /** Copies [text] and says so ([message]: what was copied; default "Copied"). */
    fun copyText(text: String, @StringRes message: Int? = null) {
        Clip.copy(context, text)
        toasts.show(message ?: R.string.page_copied)
    }

    fun clipboardText(): String? = Clip.text(context)

    /** Pastes the clipboard into the text field the user was in on the page. */
    fun pasteIntoPage() {
        val text = clipboardText()
        if (text == null) {
            toasts.show(R.string.page_clipboard_empty)
            return
        }
        // The helper remembers the field the user was in (our menu took focus from it); without it,
        // type into whatever Gecko still has focused.
        if (!helper.paste(text)) {
            engine.typeText(text) { ok -> if (!ok) toasts.show(R.string.page_pick_field) }
        }
    }

    // --- Zoom ---

    /** Zoom of the page on screen. */
    var pageZoom by mutableFloatStateOf(zooms.default)
        private set

    /**
     * Makes the whole page smaller or bigger (helps with windows that don't fit the screen) and
     * remembers it for the site. [delta] 0 goes back to the default zoom (Settings → Appearance).
     */
    fun changeZoom(delta: Float) {
        val host = hostOf(engine.current.url)
        val target = if (delta == 0f) zooms.default else pageZoom + delta
        val z = if (engine.current.incognito) {
            // Incognito: only until its tabs close, never written down. Back at the default (and
            // no zoom of its own outside incognito), the site follows the default again.
            SiteZooms.clamp(target).also {
                if (it == zooms.default && zooms.own(host) == null) incognitoZooms.remove(host)
                else if (host.isNotBlank()) incognitoZooms[host] = it
            }
        } else {
            zooms.set(host, target)
        }
        pageZoom = z
        val zoomed = helper.setZoom(z)
        // Zoom mode shows the zoom itself.
        when {
            !zoomed -> toasts.show(R.string.page_no_zoom)
            !zoomMode -> toasts.show(R.string.page_zoom, (z * 100).roundToInt())
        }
    }

    /**
     * Zoom − / + from a remote button. [repeat]: the button is held; then a step every so often,
     * so the page can lay itself out again (separate presses all count).
     */
    fun stepZoom(delta: Float, repeat: Boolean) {
        val now = SystemClock.uptimeMillis()
        if (repeat && now - lastZoomStep < ZOOM_REPEAT_MS) return
        lastZoomStep = now
        changeZoom(delta)
    }

    private var lastZoomStep = 0L

    /** Settings → Appearance → Page zoom changed: open pages without a zoom of their own follow it. */
    fun onDefaultZoom(zoom: Float) {
        zooms.default = zoom
        engine.tabs.filter { it.hasPage }.forEach { tab ->
            val host = hostOf(tab.url)
            if (zooms.own(host) != null || (tab.incognito && host in incognitoZooms)) return@forEach
            helper.setZoom(zoom, tab.session)
        }
        pageZoom = zoomOf(hostOf(engine.current.url), engine.current.incognito)
    }

    /** Another tab or site is on screen. */
    fun onPageChanged(url: String) {
        pageZoom = zoomOf(hostOf(url), engine.current.incognito)
        stopZoomMode()
    }

    /** Tabs were opened or closed: once no incognito tab is left, their zooms go. */
    fun onTabsChanged() {
        if (engine.tabs.none { it.incognito }) incognitoZooms.clear()
    }

    /** Zooms set in incognito tabs: kept in memory while any of them is open. */
    private val incognitoZooms = HashMap<String, Float>()

    private fun zoomOf(host: String, incognito: Boolean): Float =
        (if (incognito) incognitoZooms[host] else null) ?: zooms.of(host)

    // --- Zoom mode: ▲ ▶ bigger, ▼ ◀ smaller, OK or Back leave ---

    var zoomMode by mutableStateOf(false)
        private set

    fun toggleZoomMode() {
        if (zoomMode) stopZoomMode() else {
            zoomMode = true
            pageZoom = zoomOf(hostOf(engine.current.url), engine.current.incognito)
        }
    }

    fun stopZoomMode() {
        zoomMode = false
    }

    /** Returns true if the key went to zoom mode. */
    fun onZoomKey(event: KeyEvent): Boolean {
        if (!zoomMode || nav.overlay != Overlay.NONE) return false
        val down = event.action == KeyEvent.ACTION_DOWN
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_RIGHT -> if (down) stepZoom(ZOOM_STEP, event.repeatCount > 0)
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT -> if (down) stepZoom(-ZOOM_STEP, event.repeatCount > 0)
            // OK leaves on its key-up, so the page doesn't get the rest of the press.
            in OK_KEYS -> if (!down) stopZoomMode()
            else -> return false
        }
        return true
    }

    // --- Messages from the page helper ---

    val helperListener = object : PageHelper.Listener {
        override fun onPageReady(session: GeckoSession, host: String) {
            val incognito = engine.tabs.firstOrNull { it.session === session }?.incognito == true
            val z = zoomOf(host, incognito)
            if (z != 1f) helper.setZoom(z, session)
            if (session === engine.session) pageZoom = z
        }

        override fun onSelectedText(text: String) = showSelectedText(text)

        override fun onPasted(ok: Boolean) {
            if (!ok) toasts.show(R.string.page_pick_field)
        }
    }

    companion object {
        /** One step of Zoom − / + (menu, remote buttons, zoom mode). */
        const val ZOOM_STEP = 0.1f
        private const val ZOOM_REPEAT_MS = 200L

        /**
         * After a long press is recognised, the page's own menu opens this much later if nothing
         * came. Past a phone's long press too (its finger stays down 250 ms after the long press),
         * so the next tap goes to the menu whole.
         */
        private const val MENU_AFTER_MS = 300L
    }
}
