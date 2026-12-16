package dev.erokhin.holt.web.state

import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.erokhin.holt.web.data.Controller
import dev.erokhin.holt.web.data.ControllerKind
import dev.erokhin.holt.web.data.ControllerList
import dev.erokhin.holt.web.data.Prefs
import dev.erokhin.holt.web.util.OK_KEYS

/**
 * Which device drives the cursor: a real remote or a phone app. They behave differently (a phone
 * app can't hold a button, so its quick taps speed the cursor up; on a remote they're aiming).
 *
 * The first time a device sends arrows or OK, Holt Web asks what it is ([asking]), with a guess
 * already picked: a device that held a button is a remote, one that only sends instant taps (down
 * and up together) is a phone. The answer is kept; Settings → Remote buttons can change it.
 */
class Controllers(private val prefs: Prefs?) {
    /** A new device to ask about. */
    data class Question(val key: String, val name: String, val guess: ControllerKind)

    var known by mutableStateOf(prefs?.let { ControllerList.decode(it.controllers) } ?: emptyList())
        private set

    var asking by mutableStateOf<Question?>(null)
        private set

    /** Whether the question may pop up now (not while typing, in the intro, …). */
    var canAsk: () -> Boolean = { true }

    /** What each unknown device did so far (this run only). */
    private class Seen(var held: Boolean = false, var instant: Int = 0, var presses: Int = 0)

    private val seen = HashMap<String, Seen>()

    /** Asked and put off with Back: not again until the next start. */
    private val later = HashSet<String>()

    fun kindOf(key: String): ControllerKind? = known.firstOrNull { it.key == key }?.kind

    /**
     * The kind for [key]: the saved answer, else the guess so far (null: no idea yet, the press
     * itself decides, see TapStreak).
     */
    fun kindOrGuess(key: String): ControllerKind? = kindOf(key) ?: seen[key]?.let(::guess)

    private fun guess(s: Seen): ControllerKind? = when {
        s.held -> ControllerKind.REMOTE
        s.instant > 0 && s.instant == s.presses -> ControllerKind.PHONE
        s.presses > 0 -> ControllerKind.REMOTE
        else -> null
    }

    /** Arrows and OK from any device go through here; other keys don't say what it is. */
    fun observe(event: KeyEvent) {
        if (!isPointerKey(event.keyCode)) return
        observe(keyOf(event), nameOf(event), event.action == KeyEvent.ACTION_DOWN, event.repeatCount, event.eventTime - event.downTime)
    }

    /** [heldMs]: on the key-up, how long it was pressed. */
    fun observe(key: String, name: String, down: Boolean, repeat: Int, heldMs: Long) {
        if (kindOf(key) != null) return
        val s = seen.getOrPut(key) { Seen() }
        if (down) {
            if (repeat > 0) s.held = true
            return
        }
        s.presses++
        if (heldMs < INSTANT_MS) s.instant++
        // Ask once the first press is over (its length is part of the guess).
        if (asking == null && key !in later && canAsk()) {
            asking = Question(key, name, guess(s) ?: ControllerKind.REMOTE)
        }
    }

    /** The answer to [asking]. */
    fun answer(kind: ControllerKind) {
        val q = asking ?: return
        asking = null
        set(q.key, q.name, kind)
    }

    /** Back on the question: ask again next time Holt Web starts. */
    fun askLater() {
        val q = asking ?: return
        asking = null
        later += q.key
    }

    fun set(key: String, name: String, kind: ControllerKind) {
        known = known.filter { it.key != key } + Controller(key, name, kind)
        save()
    }

    fun forget(key: String) {
        known = known.filter { it.key != key }
        seen.remove(key)
        save()
    }

    private fun save() {
        prefs?.controllers = ControllerList.encode(known)
    }

    companion object {
        /** A press shorter than this is a phone app's tap (down and up sent together). */
        const val INSTANT_MS = 30L

        fun isPointerKey(code: Int) = code in OK_KEYS || code == KeyEvent.KEYCODE_DPAD_UP ||
            code == KeyEvent.KEYCODE_DPAD_DOWN || code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT

        /** The device's id that survives restarts; keys injected without a device share one. */
        fun keyOf(event: KeyEvent): String = event.device?.descriptor ?: "virtual"

        fun nameOf(event: KeyEvent): String = event.device?.name?.takeIf { it.isNotBlank() } ?: "Virtual input"
    }
}
