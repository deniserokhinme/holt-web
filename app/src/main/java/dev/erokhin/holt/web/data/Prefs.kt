package dev.erokhin.holt.web.data

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import dev.erokhin.holt.web.R

/** [note]: the note under its name (a string resource, in the app's language). */
data class SearchEngine(val id: String, val name: String, val template: String, @StringRes val note: Int? = null)

object SearchEngines {
    const val CUSTOM = "custom"

    val all = listOf(
        SearchEngine("ddg", "DuckDuckGo", "https://duckduckgo.com/?q=%s", R.string.search_note_private),
        SearchEngine("ddglite", "DuckDuckGo Lite", "https://lite.duckduckgo.com/lite/?q=%s", R.string.search_note_lite),
        SearchEngine("google", "Google", "https://www.google.com/search?q=%s"),
        SearchEngine("startpage", "Startpage", "https://www.startpage.com/do/search?q=%s", R.string.search_note_startpage),
        SearchEngine("ecosia", "Ecosia", "https://www.ecosia.org/search?q=%s"),
        SearchEngine("kagi", "Kagi", "https://kagi.com/search?q=%s", R.string.search_note_kagi),
    )
}

/** Settings stored in SharedPreferences. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("holtweb", Context.MODE_PRIVATE)

    var engineId: String
        get() = sp.getString("engine", "ddg").takeIf { it == SearchEngines.CUSTOM || SearchEngines.all.any { e -> e.id == it } } ?: "ddg"
        set(v) = sp.edit().putString("engine", v).apply()

    var customTemplate: String
        get() = sp.getString("custom_template", "") ?: ""
        set(v) = sp.edit().putString("custom_template", v).apply()

    /** true — load desktop versions of sites (usually nicer on a TV). */
    var desktopMode: Boolean
        get() = sp.getBoolean("desktop", true)
        set(v) = sp.edit().putBoolean("desktop", v).apply()

    /** Cursor speed multiplier, 0.3 … 3.0. */
    var cursorSpeed: Float
        get() = sp.getFloat("cursor_speed_f", 1f)
        set(v) = sp.edit().putFloat("cursor_speed_f", v).apply()

    /** Cursor size multiplier, 0.6 … 2.5. */
    var cursorSize: Float
        get() = sp.getFloat("cursor_size", 1f)
        set(v) = sp.edit().putFloat("cursor_size", v).apply()

    /** Holding OK on a site brings up the ring of modes after this long; 0: never (see input/ModeWheel). */
    var modeWheelMs: Long
        get() = sp.getLong("mode_wheel_ms", 1000L)
        set(v) = sp.edit().putLong("mode_wheel_ms", v).apply()

    /** Text size on sites, 0.5 … 1.5 (Settings → Appearance). */
    var textSize: Float
        get() = sp.getFloat("text_size", 1f)
        set(v) = sp.edit().putFloat("text_size", v).apply()

    /** Page zoom for sites without their own, 0.5 … 2 (Settings → Appearance). */
    var defaultZoom: Float
        get() = sp.getFloat("default_zoom", 1f)
        set(v) = sp.edit().putFloat("default_zoom", v).apply()

    /** Each site's own page zoom (see SiteZooms). */
    var siteZooms: String
        get() = sp.getString("site_zooms", "") ?: ""
        set(v) = sp.edit().putString("site_zooms", v).apply()

    var themeId: String
        get() = sp.getString("theme", "holt") ?: "holt"
        set(v) = sp.edit().putString("theme", v).apply()

    /** Remote button assignments (see KeyMap); null = defaults. */
    var keyBindings: String?
        get() = sp.getString("key_bindings", null)
        set(v) = sp.edit().putString("key_bindings", v).apply()

    /** The remotes and phone apps that drove the cursor, each with its kind (see ControllerList). */
    var controllers: String
        get() = sp.getString("controllers", "[]") ?: "[]"
        set(v) = sp.edit().putString("controllers", v).apply()

    /**
     * What ◀ / ▶ pushing against the screen's edge does: a RemoteAction name, or "" for nothing.
     * Nothing until chosen (Settings → Remote buttons → Screen edges).
     */
    var leftEdge: String
        get() = sp.getString("edge_left", "") ?: ""
        set(v) = sp.edit().putString("edge_left", v).apply()

    var rightEdge: String
        get() = sp.getString("edge_right", "") ?: ""
        set(v) = sp.edit().putString("edge_right", v).apply()

    /** The first-launch welcome (add-ons, uBlock Origin) was shown and answered. */
    /** Snow on the home screen and a hat on the logo (Settings → Appearance). */
    var christmas: Boolean
        get() = sp.getBoolean("christmas", true)
        set(v) = sp.edit().putBoolean("christmas", v).apply()

    var welcomeDone: Boolean
        get() = sp.getBoolean("welcome_done", false)
        set(v) = sp.edit().putBoolean("welcome_done", v).apply()

    var fontId: String
        get() = sp.getString("font", "instrument") ?: "instrument"
        set(v) = sp.edit().putString("font", v).apply()

    var accent: String
        get() = sp.getString("accent", "holt") ?: "holt"
        set(v) = sp.edit().putString("accent", v).apply()

    /** Add-on ids shown as buttons in the top bar. */
    var pinnedAddons: Set<String>
        get() = sp.getStringSet("pinned_addons", setOf("uBlock0@raymondhill.net"))?.toSet() ?: emptySet()
        set(v) = sp.edit().putStringSet("pinned_addons", v).apply()

    /** Home background: none, aurora, sunset, ocean, bing, url. */
    var wallpaper: String
        get() = sp.getString("wallpaper", "none") ?: "none"
        set(v) = sp.edit().putString("wallpaper", v).apply()

    var wallpaperUrl: String
        get() = sp.getString("wallpaper_url", "") ?: ""
        set(v) = sp.edit().putString("wallpaper_url", v).apply()

    /** Picture chosen from the TV's gallery or sent from a phone (path in app storage). */
    var wallpaperFile: String
        get() = sp.getString("wallpaper_file", "") ?: ""
        set(v) = sp.edit().putString("wallpaper_file", v).apply()

    /** The app's language: a code (Languages.CODES), or "" to follow the TV. */
    var language: String
        get() = sp.getString("language", "") ?: ""
        set(v) = sp.edit().putString("language", v).apply()

    /** Continue watching: remember where long videos stopped (on by default). */
    var rememberVideos: Boolean
        get() = sp.getBoolean("remember_videos", true)
        set(v) = sp.edit().putBoolean("remember_videos", v).apply()

    /** Write visited pages to the history (on by default). */
    var saveHistory: Boolean
        get() = sp.getBoolean("save_history", true)
        set(v) = sp.edit().putBoolean("save_history", v).apply()

    /** Auto clear: visits older than this are deleted (an AutoClear name; OFF keeps everything). */
    var autoClearHistory: String
        get() = sp.getString("auto_clear_history", "OFF") ?: "OFF"
        set(v) = sp.edit().putString("auto_clear_history", v).apply()

    /** Links from other apps (Holt Drop): "NORMAL", "INCOGNITO" or "ASK" (see LinkOpening). */
    var outsideLinks: String
        get() = sp.getString("outside_links", "ASK") ?: "ASK"
        set(v) = sp.edit().putString("outside_links", v).apply()

    /** On start: bring back the last session's tabs (true) or show the home screen (false). */
    var restoreSession: Boolean
        get() = sp.getBoolean("restore_session", false)
        set(v) = sp.edit().putBoolean("restore_session", v).apply()

    /** Ask GitHub once a day whether a newer Holt Web is out (Settings → About). */
    var autoUpdate: Boolean
        get() = sp.getBoolean("auto_update", true)
        set(v) = sp.edit().putBoolean("auto_update", v).apply()

    /** When GitHub was last asked about a new version (ms). */
    var lastUpdateCheck: Long
        get() = sp.getLong("last_update_check", 0L)
        set(v) = sp.edit().putLong("last_update_check", v).apply()

    /** A new version the user put off with "Later": the home screen stops offering it. */
    var dismissedUpdate: String
        get() = sp.getString("dismissed_update", "") ?: ""
        set(v) = sp.edit().putString("dismissed_update", v).apply()

    /** The search engine's name; null for the user's own (the UI says "your search engine"). */
    val engineName: String?
        get() = if (engineId == SearchEngines.CUSTOM) null
        else SearchEngines.all.firstOrNull { it.id == engineId }?.name ?: "DuckDuckGo"

    private val template: String
        get() = if (engineId == SearchEngines.CUSTOM && customTemplate.contains("%s")) customTemplate
        else (SearchEngines.all.firstOrNull { it.id == engineId } ?: SearchEngines.all.first()).template

    /** Turns what the user typed into a URL: either an address or a search query. */
    fun toUrl(input: String): String {
        val text = input.trim()
        if (text.isEmpty()) return ""
        if (text.contains("://") || text.startsWith("about:")) return text
        val looksLikeHost = !text.contains(' ') &&
            (text.contains('.') || text.startsWith("localhost")) &&
            !text.endsWith('.')
        return if (looksLikeHost) "https://$text"
        else template.replace("%s", Uri.encode(text))
    }
}
