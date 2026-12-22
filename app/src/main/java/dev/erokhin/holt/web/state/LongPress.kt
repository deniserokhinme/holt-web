package dev.erokhin.holt.web.state

/**
 * One long press on the page, from OK going down to its menu (see [PageTools]). It answers:
 * - A moment after the long press (OK usually still held), should the menu open for the page
 *   itself? Yes if the page hasn't opened it for a link, an image or a field ([released]).
 * - Does a field's answer (an editable selection) belong to a long press ([forLongPress])? While
 *   OK is down (the page's own long press is as long as ours and may come first) and until after
 *   it's let go (a slow TV may answer late). Not after a short click: that's just a click.
 * - Is the page's context menu (a link, an image) welcome ([contextMenuWelcome])? Almost always:
 *   it also comes from a mouse's right click, which never goes through OK. Not right after our
 *   menu closed: that's a late one for the menu just dismissed.
 *
 * Another button during the press, before any menu ([cancel]: Back, say) cancels it: no menu for
 * the page, no field's answer, and no page's context menu until a moment after OK is let go.
 */
class LongPress(private val now: () -> Long) {
    /** OK is down. */
    private var down = false

    /**
     * When it was held long enough, later when the menu for the page opened and when OK was let go:
     * the last of these (0: no long press going).
     */
    private var at = 0L

    /** Held long enough, and no menu opened for it yet (neither the page's answer nor [released]). */
    private var waiting = false

    /** The page opened the menu during this press: no menu of our own for it. */
    private var answered = false

    /** When the menu last closed (0: not lately). */
    private var closedAt = 0L

    /** Another button went down during this press ([cancel]): it opens no menu. */
    private var cancelled = false
    private var cancelledAt = 0L

    /** OK went down (on the page or not): whatever the last long press was, it's over. */
    fun press() {
        down = true
        at = 0L
        waiting = false
        answered = false
        closedAt = 0L
        cancelled = false
    }

    /** OK went up (whether or not it was long). After a long press, late answers count from now. */
    fun up() {
        down = false
        if (at != 0L) at = now()
        if (cancelled) cancelledAt = now()
    }

    /** OK has been held on the page long enough. */
    fun held() {
        if (cancelled) return
        at = now()
        waiting = !answered
    }

    /** A field's answer belongs to the long press (see the class). */
    val forLongPress: Boolean get() = !cancelled && (down || (at != 0L && now() - at < WINDOW_MS))

    /**
     * The page's context menu may open ours (see the class). Not for a press just cancelled: a
     * moment after the cancel or after OK was let go, whichever came last (a lost key-up can't
     * keep it shut for good).
     */
    val contextMenuWelcome: Boolean get() =
        !(cancelled && now() - cancelledAt < CLOSED_MS) && (closedAt == 0L || now() - closedAt >= CLOSED_MS)

    /**
     * Another button went down (Back, say) before any menu opened: this press opens none, neither
     * ours nor the page's. Nothing to cancel without a press going (a mouse's right click stays welcome).
     */
    fun cancel() {
        if (!down && !waiting) return
        cancelled = true
        cancelledAt = now()
        at = 0L
        waiting = false
    }

    /** The page opened the menu for something under the cursor: nothing more to wait for. */
    fun answered() {
        answered = true
        waiting = false
    }

    /**
     * The long press went on a moment (OK usually still held): returns true once if the menu for
     * the page itself should open. The page's late answers still count for a while after this.
     */
    fun released(): Boolean {
        if (!waiting) return false
        waiting = false
        at = now()
        return true
    }

    /**
     * The menu went away some time ago without being closed (another panel took its place):
     * the long press is over, but that's no news to a mouse's right click now.
     */
    fun forget() {
        at = 0L
        waiting = false
    }

    /** The menu closed: the page's answers coming later aren't for it. */
    fun closed() {
        at = 0L
        waiting = false
        closedAt = now().coerceAtLeast(1L)
    }

    companion object {
        /** How long after a long press, its menu or its release (the last of them) a field's answer counts. */
        const val WINDOW_MS = 2500L

        /** How long after the menu closed the page's context menu is taken for a late one. */
        const val CLOSED_MS = 1500L
    }
}
