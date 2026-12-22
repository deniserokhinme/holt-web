package dev.erokhin.holt.web.state

/**
 * What the arrows and OK do on a page, besides moving the cursor: one mode at a time.
 * Entering one leaves the others; Back leaves the one that's on. In order of precedence: a text
 * selection under way comes first (see [Modes.current]).
 */
enum class Mode { SELECT, ZOOM, VIDEO, SCROLL }

/** The modes, each run by its own part (the cursor, page tools, video controls). */
class Modes(private val parts: Map<Mode, Part>) {
    /** One mode's switch. */
    interface Part {
        val on: Boolean

        /** Turns it on (it's off). Some can't be turned on from here (a selection starts with a long press). */
        fun start()

        /** Turns it off (it's on). */
        fun stop()
    }

    /** The mode that's on, if any. */
    val current: Mode? get() = Mode.entries.firstOrNull { parts[it]?.on == true }

    /** [mode] on, the others off. */
    fun enter(mode: Mode) {
        leaveAll(except = mode)
        val part = parts[mode] ?: return
        if (!part.on) part.start()
    }

    /** The same button again turns its mode off. */
    fun toggle(mode: Mode) {
        if (parts[mode]?.on == true) parts.getValue(mode).stop() else enter(mode)
    }

    /** Back: leaves the mode that's on. Returns false if none was. */
    fun leave(): Boolean {
        val mode = current ?: return false
        parts.getValue(mode).stop()
        return true
    }

    fun leaveAll(except: Mode? = null) {
        parts.forEach { (mode, part) -> if (mode != except && part.on) part.stop() }
    }
}
