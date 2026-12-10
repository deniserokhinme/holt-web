package dev.erokhin.holt.web.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Short messages at the bottom of the screen. */
class Toaster {
    /** The message on screen; the toast view clears it after a few seconds. */
    var text by mutableStateOf<String?>(null)

    /** Bumped for every message, so the same text shown twice restarts the timer. */
    var id by mutableIntStateOf(0)
        private set

    fun show(message: String) {
        text = message
        id++
    }
}
