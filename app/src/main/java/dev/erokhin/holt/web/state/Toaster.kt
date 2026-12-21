package dev.erokhin.holt.web.state

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Short messages at the bottom of the screen. Controllers say them in the app's language:
 * `toasts.show(R.string.history_like_added)`, or `toasts.show { getString(…) }` for more
 * ([res] are the resources in the language on screen).
 */
class Toaster(val res: () -> Resources) {
    /** The message on screen; the toast view clears it after a few seconds. */
    var text by mutableStateOf<String?>(null)

    /** Bumped for every message, so the same text shown twice restarts the timer. */
    var id by mutableIntStateOf(0)
        private set

    fun show(message: String) {
        text = message
        id++
    }

    /** A text in the current language, with its arguments. */
    fun show(@StringRes message: Int, vararg args: Any) = show(res().getString(message, *args))

    /** A message made from the resources in the current language. */
    fun show(message: Resources.() -> String) = show(res().message())
}
