package dev.erokhin.holt.web.state

import dev.erokhin.holt.web.input.Press

/**
 * What the arrows and OK do on a page besides moving the cursor. The cursor is the main state;
 * these are temporary, one at a time, and from each of them the way leads back to the cursor
 * (Back, and whatever the mode itself says, e.g. OK in zoom mode). In order of precedence: a text
 * selection under way comes first (see [Modes.current]).
 */
enum class Mode { SELECT, ZOOM, VIDEO, SCROLL }

/**
 * One temporary mode of the cursor (see state/CursorModes for the four). The common part lives
 * here: entering and leaving go through [Modes], and Back leaves the mode ([onBack]). A mode only
 * says what its own keys do ([onKey]); a key it doesn't take goes on to the cursor.
 */
abstract class CursorMode(val id: Mode) {
    /** The mode is on. Read from the part that runs it, which may also turn it off by itself. */
    abstract val on: Boolean

    /** Turns it on (it's off). */
    abstract fun start()

    /** Turns it off (it's on). */
    abstract fun stop()

    /**
     * A key while the mode is on (arrows, OK, media keys; Back comes to [onBack]). True: the mode
     * took it. False: it goes on to the cursor.
     */
    open fun onKey(press: Press): Boolean = false

    /** Back while the mode is on: back to the cursor. */
    open fun onBack() = leave()

    internal var modes: Modes? = null

    /** Back to the cursor. */
    protected fun leave() {
        modes?.leave()
    }
}

/** The cursor's temporary modes: at most one on, entering one leaves the others. */
class Modes(modes: List<CursorMode>) {
    /** In order of precedence (the [Mode] order). */
    private val all = modes.sortedBy { it.id.ordinal }

    init {
        all.forEach { it.modes = this }
    }

    private fun of(mode: Mode) = all.firstOrNull { it.id == mode }

    /** The mode that's on, if any. */
    val active: CursorMode? get() = all.firstOrNull { it.on }

    /** Which mode is on, if any. */
    val current: Mode? get() = active?.id

    /** [mode] on, the others off. */
    fun enter(mode: Mode) {
        leaveAll(except = mode)
        val m = of(mode) ?: return
        if (!m.on) m.start()
    }

    /** The same button again turns its mode off. */
    fun toggle(mode: Mode) {
        val m = of(mode) ?: return
        if (m.on) m.stop() else enter(mode)
    }

    /** Leaves the mode that's on (back to the cursor). Returns false if none was. */
    fun leave(): Boolean {
        val m = active ?: return false
        m.stop()
        return true
    }

    /** Back: the mode that's on decides (by default it leaves). Returns false if none was on. */
    fun back(): Boolean {
        val m = active ?: return false
        m.onBack()
        return true
    }

    /** A key on the page: the mode that's on takes it, or not (then it goes to the cursor). */
    fun onKey(press: Press): Boolean = active?.onKey(press) == true

    fun leaveAll(except: Mode? = null) {
        all.forEach { if (it.id != except && it.on) it.stop() }
    }
}
