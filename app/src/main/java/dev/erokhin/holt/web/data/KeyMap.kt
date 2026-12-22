package dev.erokhin.holt.web.data

import android.content.res.Resources
import android.view.KeyEvent
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.util.OK_KEYS

/** Things a remote button can do in the browser (their names: `RemoteAction.label` in i18n). */
enum class RemoteAction {
    MENU,
    TOP_BAR,
    ADDRESS,
    RELOAD,
    LIKE,
    QUICK_HISTORY,
    HISTORY,
    TABS,
    NEW_TAB,
    HOME,
    BACK,
    FORWARD,
    SCROLL_MODE,
    VIDEO_CONTROLS,
    PAGE_DOWN,
    PAGE_UP,
    ZOOM_MODE,
    ZOOM_IN,
    ZOOM_OUT,
    ;

    /** Keeps firing while the button is held. */
    val repeats: Boolean get() = this == PAGE_DOWN || this == PAGE_UP || this == ZOOM_IN || this == ZOOM_OUT
}

/**
 * Which remote button does what. A binding is a key code, optionally "held" (pressed for half a
 * second): e.g. holding Back opens the menu on remotes without a menu button.
 */
class KeyMap(private val prefs: Prefs) {
    data class Binding(val code: Int, val hold: Boolean) {
        fun encode() = (if (hold) "h" else "") + code

        /** "Menu", "Hold Back" in the app's language. */
        fun label(res: Resources): String =
            if (hold) res.getString(R.string.keys_hold, keyName(code, res)) else keyName(code, res)
    }

    var bindings: Map<Binding, RemoteAction> = load()
        private set

    fun actionFor(code: Int, hold: Boolean): RemoteAction? = bindings[Binding(code, hold)]

    /** Whether the key has a "held" action, so a short press must wait for the key-up. */
    fun hasHold(code: Int) = bindings.keys.any { it.code == code && it.hold }

    fun keysFor(action: RemoteAction): List<Binding> = bindings.filterValues { it == action }.keys.sortedBy { it.hold }

    fun assign(binding: Binding, action: RemoteAction) {
        bindings = bindings - binding + (binding to action)
        save()
    }

    fun clear(action: RemoteAction) {
        bindings = bindings.filterValues { it != action }
        save()
    }

    fun reset() {
        bindings = DEFAULTS
        save()
    }

    /** Puts back [saved] (an earlier [bindings]): undoes an assignment. */
    fun restore(saved: Map<Binding, RemoteAction>) {
        bindings = saved
        save()
    }

    private fun load(): Map<Binding, RemoteAction> {
        val raw = prefs.keyBindings ?: return DEFAULTS
        if (GAMEPAD_MARK in raw.split(';')) return decode(raw)
        // Saved before game controllers had defaults: they get them once (where not taken).
        return withGamepad(decode(raw)).also { prefs.keyBindings = encode(it) }
    }

    private fun save() {
        prefs.keyBindings = encode(bindings)
    }

    companion object {
        /** Keys the browser needs for itself (arrows, OK) or the system keeps (Home). */
        fun reserved(code: Int, hold: Boolean): Boolean = when (code) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            in OK_KEYS,
            KeyEvent.KEYCODE_HOME, KeyEvent.KEYCODE_POWER -> true
            KeyEvent.KEYCODE_BACK -> !hold // a short Back stays Back
            else -> false
        }

        fun decode(raw: String): Map<Binding, RemoteAction> = raw.split(';').mapNotNull { part ->
            val (k, v) = part.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
            val hold = k.startsWith("h")
            val code = k.removePrefix("h").toIntOrNull() ?: return@mapNotNull null
            val action = RemoteAction.entries.firstOrNull { it.name == v } ?: return@mapNotNull null
            Binding(code, hold) to action
        }.toMap()

        /** Ends with [GAMEPAD_MARK]: the game controller's defaults were offered already. */
        fun encode(bindings: Map<Binding, RemoteAction>): String =
            (bindings.entries.map { it.key.encode() + "=" + it.value.name } + GAMEPAD_MARK).joinToString(";")

        /** [saved] plus the game controller's defaults, for its buttons that do nothing there yet. */
        fun withGamepad(saved: Map<Binding, RemoteAction>): Map<Binding, RemoteAction> {
            val taken = saved.keys.map { it.code }.toSet()
            return saved + GAMEPAD_DEFAULTS.filterKeys { it.code !in taken }
        }

        private const val GAMEPAD_MARK = "pad"

        /** A game controller's (A is OK and B is Back already, see input/Gamepad). */
        val GAMEPAD_DEFAULTS: Map<Binding, RemoteAction> = mapOf(
            Binding(KeyEvent.KEYCODE_BUTTON_START, false) to RemoteAction.MENU,
            Binding(KeyEvent.KEYCODE_BUTTON_L1, false) to RemoteAction.PAGE_UP,
            Binding(KeyEvent.KEYCODE_BUTTON_R1, false) to RemoteAction.PAGE_DOWN,
            Binding(KeyEvent.KEYCODE_BUTTON_L2, false) to RemoteAction.ZOOM_OUT,
            Binding(KeyEvent.KEYCODE_BUTTON_R2, false) to RemoteAction.ZOOM_IN,
            Binding(KeyEvent.KEYCODE_BUTTON_X, false) to RemoteAction.ADDRESS,
            Binding(KeyEvent.KEYCODE_BUTTON_Y, false) to RemoteAction.TABS,
        )

        val DEFAULTS: Map<Binding, RemoteAction> = mapOf(
            Binding(KeyEvent.KEYCODE_MENU, false) to RemoteAction.MENU,
            Binding(KeyEvent.KEYCODE_INFO, false) to RemoteAction.MENU,
            Binding(KeyEvent.KEYCODE_GUIDE, false) to RemoteAction.MENU,
            Binding(KeyEvent.KEYCODE_BACK, true) to RemoteAction.MENU,
            Binding(KeyEvent.KEYCODE_CHANNEL_DOWN, false) to RemoteAction.PAGE_DOWN,
            Binding(KeyEvent.KEYCODE_PAGE_DOWN, false) to RemoteAction.PAGE_DOWN,
            Binding(KeyEvent.KEYCODE_CHANNEL_UP, false) to RemoteAction.PAGE_UP,
            Binding(KeyEvent.KEYCODE_PAGE_UP, false) to RemoteAction.PAGE_UP,
            Binding(KeyEvent.KEYCODE_PROG_RED, false) to RemoteAction.RELOAD,
            Binding(KeyEvent.KEYCODE_PROG_GREEN, false) to RemoteAction.LIKE,
            Binding(KeyEvent.KEYCODE_PROG_YELLOW, false) to RemoteAction.QUICK_HISTORY,
            Binding(KeyEvent.KEYCODE_PROG_BLUE, false) to RemoteAction.TABS,
        ) + GAMEPAD_DEFAULTS

        fun keyName(code: Int, res: Resources): String {
            val name = when (code) {
                KeyEvent.KEYCODE_BACK -> R.string.keys_back
                KeyEvent.KEYCODE_MENU -> R.string.keys_menu
                KeyEvent.KEYCODE_INFO -> R.string.keys_info
                KeyEvent.KEYCODE_GUIDE -> R.string.keys_guide
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> R.string.keys_play_pause
                KeyEvent.KEYCODE_MEDIA_PLAY -> R.string.keys_play
                KeyEvent.KEYCODE_MEDIA_PAUSE -> R.string.keys_pause
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> R.string.keys_fast_forward
                KeyEvent.KEYCODE_MEDIA_REWIND -> R.string.keys_rewind
                KeyEvent.KEYCODE_MEDIA_NEXT -> R.string.keys_next
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> R.string.keys_previous
                KeyEvent.KEYCODE_MEDIA_STOP -> R.string.keys_stop
                KeyEvent.KEYCODE_CHANNEL_UP -> R.string.keys_channel_up
                KeyEvent.KEYCODE_CHANNEL_DOWN -> R.string.keys_channel_down
                KeyEvent.KEYCODE_PAGE_UP -> R.string.keys_page_up
                KeyEvent.KEYCODE_PAGE_DOWN -> R.string.keys_page_down
                KeyEvent.KEYCODE_PROG_RED -> R.string.keys_red
                KeyEvent.KEYCODE_PROG_GREEN -> R.string.keys_green
                KeyEvent.KEYCODE_PROG_YELLOW -> R.string.keys_yellow
                KeyEvent.KEYCODE_PROG_BLUE -> R.string.keys_blue
                KeyEvent.KEYCODE_SETTINGS -> R.string.keys_settings
                KeyEvent.KEYCODE_TV_INPUT -> R.string.keys_input
                KeyEvent.KEYCODE_SEARCH -> R.string.keys_search
                KeyEvent.KEYCODE_BOOKMARK -> R.string.keys_bookmark
                KeyEvent.KEYCODE_CAPTIONS -> R.string.keys_subtitles
                KeyEvent.KEYCODE_MEDIA_AUDIO_TRACK -> R.string.keys_audio
                else -> null
            }
            val string = KeyEvent.keyCodeToString(code)
            return when {
                name != null -> res.getString(name)
                code in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> "${code - KeyEvent.KEYCODE_0}"
                // A game controller's: A, X, L1, START…
                string.startsWith("KEYCODE_BUTTON_") -> string.removePrefix("KEYCODE_BUTTON_")
                else -> string.removePrefix("KEYCODE_").lowercase()
                    .replace('_', ' ').replaceFirstChar { it.uppercase() }
            }
        }
    }
}
