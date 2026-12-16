package dev.erokhin.holt.web.data

import android.view.KeyEvent
import dev.erokhin.holt.web.util.OK_KEYS

/** Things a remote button can do in the browser. */
enum class RemoteAction(val label: String, val note: String) {
    MENU("Open the menu", "browser menu with all actions"),
    TOP_BAR("Go to the top bar", "address, tabs and buttons"),
    ADDRESS("Edit the address", "type a site or a search"),
    RELOAD("Reload the page", ""),
    LIKE("Like / unlike the page", ""),
    QUICK_HISTORY("History panel", "the panel on the right"),
    HISTORY("History screen", ""),
    TABS("Tabs", "all open tabs"),
    NEW_TAB("New tab", ""),
    HOME("Home screen", ""),
    BACK("Back", ""),
    FORWARD("Forward", ""),
    SCROLL_MODE("Cursor / scroll mode", "arrows scroll the page"),
    VIDEO_CONTROLS("Cursor / video controls", "OK, ◀ ▶ play, pause and seek the video, even not full screen"),
    PAGE_DOWN("Page down", ""),
    PAGE_UP("Page up", ""),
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
        val label: String get() = (if (hold) "Hold " else "") + keyName(code)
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

        fun keyName(code: Int): String = when (code) {
            KeyEvent.KEYCODE_BACK -> "Back"
            KeyEvent.KEYCODE_MENU -> "Menu"
            KeyEvent.KEYCODE_INFO -> "Info"
            KeyEvent.KEYCODE_GUIDE -> "Guide"
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> "Play/Pause"
            KeyEvent.KEYCODE_MEDIA_PLAY -> "Play"
            KeyEvent.KEYCODE_MEDIA_PAUSE -> "Pause"
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> "Fast forward"
            KeyEvent.KEYCODE_MEDIA_REWIND -> "Rewind"
            KeyEvent.KEYCODE_MEDIA_NEXT -> "Next"
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> "Previous"
            KeyEvent.KEYCODE_MEDIA_STOP -> "Stop"
            KeyEvent.KEYCODE_CHANNEL_UP -> "Channel +"
            KeyEvent.KEYCODE_CHANNEL_DOWN -> "Channel −"
            KeyEvent.KEYCODE_PAGE_UP -> "Page up"
            KeyEvent.KEYCODE_PAGE_DOWN -> "Page down"
            KeyEvent.KEYCODE_PROG_RED -> "Red"
            KeyEvent.KEYCODE_PROG_GREEN -> "Green"
            KeyEvent.KEYCODE_PROG_YELLOW -> "Yellow"
            KeyEvent.KEYCODE_PROG_BLUE -> "Blue"
            KeyEvent.KEYCODE_SETTINGS -> "Settings"
            KeyEvent.KEYCODE_TV_INPUT -> "Input"
            KeyEvent.KEYCODE_SEARCH -> "Search"
            KeyEvent.KEYCODE_BOOKMARK -> "Bookmark"
            KeyEvent.KEYCODE_CAPTIONS -> "Subtitles"
            KeyEvent.KEYCODE_MEDIA_AUDIO_TRACK -> "Audio"
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> "${code - KeyEvent.KEYCODE_0}"
            else -> KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_").lowercase()
                .replace('_', ' ').replaceFirstChar { it.uppercase() }
        }
    }
}
