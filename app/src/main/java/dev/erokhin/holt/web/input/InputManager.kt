package dev.erokhin.holt.web.input

import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyEvent
import android.view.MotionEvent
import dev.erokhin.holt.web.data.ControllerKind
import dev.erokhin.holt.web.state.Controllers

/**
 * Where every key and controller motion comes in (from MainActivity). Keeps one [Remote] per
 * device, by its key (see state/Controllers), made the first time the device sends something;
 * each event goes to its device first, which reads it its own way, then to the [router], which
 * decides who gets it (settings, an action, a mode, the cursor, the UI).
 *
 * What a device is: a controller (it sent something as a gamepad or joystick), a phone app (as
 * state/Controllers knows it: detected, or answered by the user), else a remote. A device not
 * known yet is a remote; once it's known as something else its object is replaced (its held
 * buttons and the presses under way go over to the new one).
 */
class InputManager(private val kindOf: (deviceKey: String) -> ControllerKind?) {
    /** Who decides where a key goes (KeyRouter); set by the app once it's made. */
    lateinit var router: Router

    interface Router {
        /** [event] from [from], as the device reads it; true if it was used. */
        fun onKey(event: KeyEvent, from: Remote): Boolean

        /** A controller's motion (sticks, D-pad, triggers); keys made of it go to [send]. */
        fun onMotion(event: MotionEvent, from: GamepadRemote, send: (KeyEvent) -> Unit): Boolean

        fun onWindowFocus(hasFocus: Boolean) {}
    }

    private val remotes = HashMap<String, Remote>()

    /** Devices seen sending as a controller: they stay controllers. */
    private val gamepads = HashSet<String>()

    /** Every device seen so far. */
    val all: Collection<Remote> get() = remotes.values

    /**
     * A key from Android. True if it was used; false lets [ui] (Android, the focused UI) have it.
     * A key a device stands in for another (a controller's A as OK) is always used: the stand-in
     * goes to [ui] if nobody here wants it, or Android would send its own stand-in next.
     */
    fun onKey(event: KeyEvent, ui: (KeyEvent) -> Boolean): Boolean {
        val remote = of(event)
        val e = remote.read(event) ?: return true
        if (e === event) return router.onKey(e, remote) || ui(e)
        if (!router.onKey(e, remote)) ui(e)
        return true
    }

    /** A motion from Android: a controller's sticks, D-pad and triggers. Keys made of it go to [send]. */
    fun onMotion(event: MotionEvent, send: (KeyEvent) -> Unit): Boolean {
        if (!event.isFromSource(InputDevice.SOURCE_JOYSTICK) || event.action != MotionEvent.ACTION_MOVE) return false
        val pad = of(event) as? GamepadRemote ?: return false
        return router.onMotion(event, pad, send)
    }

    fun onWindowFocus(hasFocus: Boolean) = router.onWindowFocus(hasFocus)

    /** The device of [event]. */
    fun of(event: InputEvent): Remote {
        val key = Controllers.keyOf(event)
        if (event.isFromSource(InputDevice.SOURCE_JOYSTICK) || event.isFromSource(InputDevice.SOURCE_GAMEPAD)) gamepads += key
        return of(key).also { r ->
            val device = event.device
            r.name = Controllers.nameOf(event)
            r.phoneService = device != null && Controllers.isPhoneService(device.vendorId, device.productId, device.name)
            r.software = device == null || device.isVirtual
        }
    }

    /** The device by its key (made now if it's new, or remade if what it is changed). */
    fun of(key: String): Remote {
        val kind = when {
            kindOf(key) == ControllerKind.PHONE -> Remote.Kind.PHONE
            key in gamepads -> Remote.Kind.GAMEPAD
            else -> Remote.Kind.TV
        }
        val old = remotes[key]
        if (old != null && old.kind == kind) return old
        val hold = old?.hold ?: KeyHold()
        val remote = when (kind) {
            Remote.Kind.TV -> TvRemote(key, hold)
            Remote.Kind.PHONE -> PhoneRemote(key, hold)
            Remote.Kind.GAMEPAD -> GamepadRemote(key, hold)
        }
        old?.let {
            remote.owners.putAll(it.owners)
            remote.name = it.name
            remote.phoneService = it.phoneService
            remote.software = it.software
        }
        remotes[key] = remote
        return remote
    }

    /** For tests: [key] sent something as a controller. */
    internal fun gamepad(key: String): Remote {
        gamepads += key
        return of(key)
    }
}
