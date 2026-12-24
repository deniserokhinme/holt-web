package dev.erokhin.holt.web.util

import android.view.KeyEvent

/**
 * One key press, as the devices and KeyRouter read it (a plain value, so they can be tested without
 * Android). [heldMs]: how long it has been down; [canceled]: a key-up the TV cut off (it took the
 * focus away while the button was held).
 */
data class Press(val code: Int, val down: Boolean, val repeat: Int, val time: Long, val heldMs: Long, val canceled: Boolean = false) {
    companion object {
        fun of(event: KeyEvent) = Press(
            event.keyCode, event.action == KeyEvent.ACTION_DOWN, event.repeatCount, event.eventTime, event.eventTime - event.downTime,
            event.isCanceled,
        )
    }
}
