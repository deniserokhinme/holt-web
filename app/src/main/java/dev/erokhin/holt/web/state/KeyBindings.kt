package dev.erokhin.holt.web.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.data.KeyMap
import dev.erokhin.holt.web.data.Prefs
import dev.erokhin.holt.web.data.RemoteAction
import dev.erokhin.holt.web.i18n.label

/** Settings → Remote buttons: which button does what, and assigning a new one. */
class KeyBindings(private val prefs: Prefs, private val toasts: Toaster) {
    val map = KeyMap(prefs)

    /** ◀ pushed against the left edge of the screen (null = nothing). */
    var leftEdge: RemoteAction?
        get() = left
        set(v) {
            left = v
            prefs.leftEdge = v?.name.orEmpty()
        }

    /** ▶ pushed against the right edge of the screen (null = nothing). */
    var rightEdge: RemoteAction?
        get() = right
        set(v) {
            right = v
            prefs.rightEdge = v?.name.orEmpty()
        }

    private var left by mutableStateOf(edgeAction(prefs.leftEdge))
    private var right by mutableStateOf(edgeAction(prefs.rightEdge))

    private fun edgeAction(name: String) = RemoteAction.entries.firstOrNull { it.name == name }

    /** Bumped on changes, so the settings list redraws. */
    var version by mutableIntStateOf(0)
        private set

    /** Waiting for a button press to assign to this action. */
    var capturing by mutableStateOf<RemoteAction?>(null)

    fun keysFor(action: RemoteAction): List<KeyMap.Binding> {
        version
        return map.keysFor(action)
    }

    fun assign(code: Int, hold: Boolean) {
        val action = capturing ?: return
        capturing = null
        val binding = KeyMap.Binding(code, hold)
        if (KeyMap.reserved(code, hold)) {
            toasts.show { getString(R.string.remote_reserved, binding.label(this)) }
            return
        }
        map.assign(binding, action)
        version++
        toasts.show { "${binding.label(this)} → ${getString(action.label)}" }
    }

    fun clear(action: RemoteAction) {
        map.clear(action)
        version++
    }

    fun reset() {
        map.reset()
        version++
        toasts.show(R.string.remote_reset_done)
    }
}
