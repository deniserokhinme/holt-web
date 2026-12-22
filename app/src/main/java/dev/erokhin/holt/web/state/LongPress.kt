package dev.erokhin.holt.web.state

/**
 * One long press on the page, from OK going down to its menu (see [PageTools]). It answers two
 * questions:
 * - Once OK is let go, should the menu open for the page itself? Yes if the page hasn't opened
 *   it for a link, an image or a field, however long OK was held ([released]).
 * - Does a signal from the page (Gecko's context menu, an editable selection) belong to this
 *   long press? Yes until a little after OK is let go ([recent]); a slow TV may send it late.
 *   Not after the next press or once the menu closed: a click into a field then is just a click.
 */
class LongPress(private val now: () -> Long) {
    /** When it was held long enough, later when it was let go (0: no long press going). */
    private var at = 0L

    /** Held long enough, not let go yet, and nothing opened the menu. */
    private var waiting = false

    /** OK went down (on the page or not): whatever the last long press was, it's over. */
    fun press() {
        at = 0L
        waiting = false
    }

    /** OK has been held on the page long enough. */
    fun held() {
        at = now()
        waiting = true
    }

    /** A signal from the page still belongs to the long press. */
    val recent: Boolean get() = at != 0L && now() - at < WINDOW_MS

    /** The page opened the menu for something under the cursor: nothing more to wait for. */
    fun answered() {
        waiting = false
    }

    /**
     * OK was let go (a moment ago): returns true once if the menu for the page itself should
     * open. The page's late signals still count for a while after this.
     */
    fun released(): Boolean {
        if (!waiting) return false
        waiting = false
        at = now()
        return true
    }

    /** The menu closed: later signals from the page aren't for it. */
    fun closed() {
        at = 0L
        waiting = false
    }

    companion object {
        /** How long after a long press (or its release) the page's signals count. */
        const val WINDOW_MS = 2500L
    }
}
