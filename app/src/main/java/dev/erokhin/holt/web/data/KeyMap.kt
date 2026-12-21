package dev.erokhin.holt.web.data

import android.view.KeyEvent
import dev.erokhin.holt.web.i18n.Texts
import dev.erokhin.holt.web.i18n.with
import dev.erokhin.holt.web.util.OK_KEYS

/** Things a remote button can do in the browser (their names: [Texts.RemoteActions]). */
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
    ;

    /** Keeps firing while the button is held. */
    val repeats: Boolean get() = this == PAGE_DOWN || this == PAGE_UP
}

/**
 * Which remote button does what. A binding is a key code, optionally "held" (pressed for half a
 * second): e.g. holding Back opens the menu on remotes without a menu button.
 */
class KeyMap(private val prefs: Prefs) {
    data class Binding(val code: Int, val hold: Boolean) {
        fun encode() = (if (hold) "h" else "") + code

        /** "Menu", "Hold Back" in the app's language. */
        fun label(s: Texts.Keys): String = if (hold) s.hold.with("key" to keyName(code, s)) else keyName(code, s)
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

    private fun load(): Map<Binding, RemoteAction> {
        val raw = prefs.keyBindings ?: return DEFAULTS
        return raw.split(';').mapNotNull { part ->
            val (k, v) = part.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
            val hold = k.startsWith("h")
            val code = k.removePrefix("h").toIntOrNull() ?: return@mapNotNull null
            val action = RemoteAction.entries.firstOrNull { it.name == v } ?: return@mapNotNull null
            Binding(code, hold) to action
        }.toMap()
    }

    private fun save() {
        prefs.keyBindings = bindings.entries.joinToString(";") { it.key.encode() + "=" + it.value.name }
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
        )

        fun keyName(code: Int, s: Texts.Keys): String = when (code) {
            KeyEvent.KEYCODE_BACK -> s.back
            KeyEvent.KEYCODE_MENU -> s.menu
            KeyEvent.KEYCODE_INFO -> s.info
            KeyEvent.KEYCODE_GUIDE -> s.guide
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> s.playPause
            KeyEvent.KEYCODE_MEDIA_PLAY -> s.play
            KeyEvent.KEYCODE_MEDIA_PAUSE -> s.pause
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> s.fastForward
            KeyEvent.KEYCODE_MEDIA_REWIND -> s.rewind
            KeyEvent.KEYCODE_MEDIA_NEXT -> s.next
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> s.previous
            KeyEvent.KEYCODE_MEDIA_STOP -> s.stop
            KeyEvent.KEYCODE_CHANNEL_UP -> s.channelUp
            KeyEvent.KEYCODE_CHANNEL_DOWN -> s.channelDown
            KeyEvent.KEYCODE_PAGE_UP -> s.pageUp
            KeyEvent.KEYCODE_PAGE_DOWN -> s.pageDown
            KeyEvent.KEYCODE_PROG_RED -> s.red
            KeyEvent.KEYCODE_PROG_GREEN -> s.green
            KeyEvent.KEYCODE_PROG_YELLOW -> s.yellow
            KeyEvent.KEYCODE_PROG_BLUE -> s.blue
            KeyEvent.KEYCODE_SETTINGS -> s.settings
            KeyEvent.KEYCODE_TV_INPUT -> s.input
            KeyEvent.KEYCODE_SEARCH -> s.search
            KeyEvent.KEYCODE_BOOKMARK -> s.bookmark
            KeyEvent.KEYCODE_CAPTIONS -> s.subtitles
            KeyEvent.KEYCODE_MEDIA_AUDIO_TRACK -> s.audio
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> "${code - KeyEvent.KEYCODE_0}"
            else -> KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_").lowercase()
                .replace('_', ' ').replaceFirstChar { it.uppercase() }
        }
    }
}
