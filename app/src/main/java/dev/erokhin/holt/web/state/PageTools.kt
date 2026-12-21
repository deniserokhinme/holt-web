package dev.erokhin.holt.web.state

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.erokhin.holt.web.engine.BrowserEngine
import dev.erokhin.holt.web.engine.PageHelper
import dev.erokhin.holt.web.engine.copySelection
import dev.erokhin.holt.web.engine.typeText
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.util.Clip
import dev.erokhin.holt.web.util.hostOf
import org.mozilla.geckoview.GeckoSession

/**
 * What the remote does to the page itself: the long-press menu (links, images, selected text,
 * paste), selecting text with the cursor, the clipboard and page zoom.
 */
class PageTools(
    private val engine: BrowserEngine,
    private val helper: PageHelper,
    private val nav: Navigator,
    private val toasts: Toaster,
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

    /** A long press landed on plain text: once OK is released, the cursor starts selecting. */
    private var pendingTextSelection = false

    private var longPressAt = 0L

    /** OK has been held on the page long enough to count as a long press. */
    fun onLongPress() {
        longPressAt = SystemClock.uptimeMillis()
        pendingTextSelection = false
    }

    /**
     * The long press that just ended selected plain text: true once, then it's used up (a later
     * tap mustn't start selecting from an old long press).
     */
    fun takePendingSelection(): Boolean {
        val pending = pendingTextSelection && recentLongPress()
        pendingTextSelection = false
        return pending
    }

    private fun recentLongPress() = SystemClock.uptimeMillis() - longPressAt < 2500

    fun onContextMenu(element: GeckoSession.ContentDelegate.ContextElement) {
        if (element.linkUri.isNullOrBlank() && element.srcUri.isNullOrBlank()) return
        contextElement = element
        openMenu()
    }

    fun onSelection(sel: GeckoSession.SelectionActionDelegate.Selection?) {
        // While the menu is open keep what we captured; the page's selection goes away on blur.
        if (sel == null || nav.overlay == Overlay.CONTEXT || !recentLongPress()) return
        val editable = sel.isActionAvailable(GeckoSession.SelectionActionDelegate.ACTION_PASTE) ||
            (sel.flags and GeckoSession.SelectionActionDelegate.FLAG_IS_EDITABLE) != 0
        if (editable) {
            selectedText = sel.text.takeIf { it.isNotBlank() }
            canPaste = true
            openMenu()
        } else {
            pendingTextSelection = true
        }
    }

    fun closeMenu() {
        contextElement = null
        selectedText = null
        canPaste = false
        nav.close(Overlay.CONTEXT)
    }

    private fun openMenu() {
        if (!nav.browsing) return
        if (nav.overlay == Overlay.POPUP) closePopup()
        nav.overlay = Overlay.CONTEXT
    }

    private fun showSelectedText(text: String) {
        if (text.isEmpty()) {
            toasts.show(R.string.page_nothing_selected)
            return
        }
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

    /** Page zoom per site for this run (1 = normal). */
    private val zoomByHost = HashMap<String, Float>()

    /** Zoom of the page on screen. */
    var pageZoom by mutableFloatStateOf(1f)
        private set

    /** Makes the whole page smaller or bigger (helps with windows that don't fit the screen). [delta] 0 resets. */
    fun changeZoom(delta: Float) {
        val z = if (delta == 0f) 1f else (pageZoom + delta).coerceIn(0.5f, 2f)
        val rounded = Math.round(z * 10f) / 10f
        val host = hostOf(engine.current.url)
        if (host.isNotBlank()) zoomByHost[host] = rounded
        pageZoom = rounded
        val zoomed = helper.setZoom(rounded)
        if (zoomed) toasts.show(R.string.page_zoom, (rounded * 100).toInt()) else toasts.show(R.string.page_no_zoom)
    }

    /** Another tab or site is on screen. */
    fun onPageChanged(url: String) {
        pageZoom = zoomByHost[hostOf(url)] ?: 1f
    }

    // --- Messages from the page helper ---

    val helperListener = object : PageHelper.Listener {
        override fun onPageReady(session: GeckoSession, host: String) {
            val z = zoomByHost[host] ?: 1f
            if (z != 1f) helper.setZoom(z, session)
            if (session === engine.session) pageZoom = z
        }

        override fun onSelectedText(text: String) = showSelectedText(text)

        override fun onPasted(ok: Boolean) {
            if (!ok) toasts.show(R.string.page_pick_field)
        }
    }
}
