package dev.erokhin.holt.web.state

import android.view.InputEvent
import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.erokhin.holt.web.data.Controller
import dev.erokhin.holt.web.data.ControllerKind
import dev.erokhin.holt.web.data.ControllerList
import dev.erokhin.holt.web.data.Prefs
import dev.erokhin.holt.web.input.Timing
import dev.erokhin.holt.web.util.OK_KEYS

/**
 * Which device drives the cursor: a real remote or a phone app. They behave differently (a phone
 * app can't hold a button, so its quick taps speed the cursor up; on a remote they're aiming).
 *
 * Most devices tell by themselves, the first time they send arrows or OK:
 * - the Google TV remote service (the phone app, and other apps on its protocol) is a phone;
 * - a device of its own (Bluetooth, infrared, USB) that pressed a button for a normal while,
 *   not instantly, is a remote.
 * The rest (keys sent by software, or a device that only taps instantly) is asked about
 * ([asking]), with a guess already picked: a device that held a button is a remote, one that only
 * sends instant taps (down and up together) is a phone. Either way it's kept in [known], and
 * Settings → Remote buttons can change it.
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
        val device = event.device
        observe(
            keyOf(event), nameOf(event), event.action == KeyEvent.ACTION_DOWN, event.repeatCount, event.eventTime - event.downTime,
            phoneService = device != null && isPhoneService(device.vendorId, device.productId, device.name),
            software = device == null || device.isVirtual,
        )
    }

    /**
     * [heldMs]: on the key-up, how long it was pressed. [phoneService]: the device is the Google TV
     * remote service. [software]: keys sent by software (no device of their own), which could be anything.
     */
    fun observe(
        key: String, name: String, down: Boolean, repeat: Int, heldMs: Long,
        phoneService: Boolean = false, software: Boolean = false,
    ) {
        if (kindOf(key) != null) return
        if (phoneService) {
            set(key, name, ControllerKind.PHONE)
            return
        }
        val s = seen.getOrPut(key) { Seen() }
        if (down) {
            if (repeat > 0) s.held = true
            return
        }
        s.presses++
        if (heldMs < INSTANT_MS) s.instant++
        // A press that took a while comes from a real button: a remote, no need to ask.
        if (!software && guess(s) == ControllerKind.REMOTE) {
            seen.remove(key)
            if (asking?.key == key) asking = null
            set(key, name, ControllerKind.REMOTE)
            return
        }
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
        const val INSTANT_MS = Timing.INSTANT

        fun isPointerKey(code: Int) = code in OK_KEYS || code == KeyEvent.KEYCODE_DPAD_UP ||
            code == KeyEvent.KEYCODE_DPAD_DOWN || code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT

        /**
         * The Google TV remote service: the phone app (and other apps on its protocol) press keys
         * through a virtual device of Google's, "virtual-remote" (checked on a TCL Google TV).
         */
        fun isPhoneService(vendorId: Int, productId: Int, name: String?): Boolean =
            (vendorId == GOOGLE_VENDOR && productId == REMOTE_SERVICE_PRODUCT) || name == "virtual-remote"

        private const val GOOGLE_VENDOR = 0x18d1
        private const val REMOTE_SERVICE_PRODUCT = 0x0100

        /** The device's id that survives restarts; keys injected without a device share one. */
        fun keyOf(event: InputEvent): String = event.device?.descriptor ?: "virtual"

        fun nameOf(event: KeyEvent): String = event.device?.name?.takeIf { it.isNotBlank() } ?: "Virtual input"
    }
}
