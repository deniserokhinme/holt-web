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
    var capturing: RemoteAction?
        get() = waitingFor
        set(v) {
            waitingFor = v
            // A new wait: an older assignment is settled, the TV's button can't undo it any more.
            if (v != null) undo = null
        }

    private var waitingFor by mutableStateOf<RemoteAction?>(null)

    fun keysFor(action: RemoteAction): List<KeyMap.Binding> {
        version
        return map.keysFor(action)
    }

    /** The last assignment, to undo if the TV turns out to use that button too ([takenBySystem]). */
    private class Undo(val code: Int, val action: RemoteAction, val before: Map<KeyMap.Binding, RemoteAction>)

    private var undo: Undo? = null

    fun assign(code: Int, hold: Boolean) {
        val action = capturing ?: return
        capturing = null
        val binding = KeyMap.Binding(code, hold)
        if (KeyMap.reserved(code, hold)) {
            toasts.show { getString(R.string.remote_reserved, binding.label(this)) }
            return
        }
        undo = Undo(code, action, map.bindings)
        map.assign(binding, action)
        version++
        toasts.show { "${binding.label(this)} → ${getString(action.label)}" }
    }

    /**
     * The TV opened something of its own right after [code] was pressed for assigning: it's the
     * TV's button. A fresh assignment of it is undone, and the next press is awaited again.
     */
    fun takenBySystem(code: Int) {
        val last = undo?.takeIf { it.code == code }
        undo = null
        if (last != null) {
            map.restore(last.before)
            version++
            capturing = last.action
        }
        toasts.show { getString(R.string.remote_system_key, KeyMap.keyName(code, this)) }
    }

    fun clear(action: RemoteAction) {
        undo = null
        map.clear(action)
        version++
    }

    fun reset() {
        undo = null
        map.reset()
        version++
        toasts.show(R.string.remote_reset_done)
    }
}
