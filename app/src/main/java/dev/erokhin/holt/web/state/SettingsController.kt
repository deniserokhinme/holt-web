package dev.erokhin.holt.web.state

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.net.Uri
import dev.erokhin.holt.web.data.Prefs
import dev.erokhin.holt.web.data.SearchEngines
import dev.erokhin.holt.web.data.SiteZooms
import dev.erokhin.holt.web.engine.BrowserEngine
import dev.erokhin.holt.web.R
import java.io.File
import java.time.LocalDate

/** User settings that the UI shows and changes; each change is saved right away. */
class SettingsController(
    private val prefs: Prefs,
    private val engine: BrowserEngine,
    private val toasts: Toaster,
    private val filesDir: File,
) {
    // --- First launch ---

    var welcomeDone by mutableStateOf(prefs.welcomeDone)
        private set

    fun finishWelcome() {
        prefs.welcomeDone = true
        welcomeDone = true
    }

    // --- Search ---

    var engineId by mutableStateOf(prefs.engineId)
        private set
    var engineName by mutableStateOf(prefs.engineName)
        private set
    val customTemplate: String get() = prefs.customTemplate

    fun selectEngine(id: String) {
        prefs.engineId = id
        engineId = id
        engineName = prefs.engineName
    }

    fun setCustomEngine(template: String) {
        prefs.customTemplate = template
        if (template.contains("%s")) selectEngine(SearchEngines.CUSTOM)
    }

    // --- Sites ---

    /** Desktop sites by default (a tab can ask for the other version from the menu). */
    var desktopMode by mutableStateOf(prefs.desktopMode)
        private set

    fun changeDesktopMode(desktop: Boolean) {
        prefs.desktopMode = desktop
        desktopMode = desktop
        engine.setDefaultDesktop(desktop)
    }

    /** Visited pages go to the history; off = nothing is written (Settings also clears what's there). */
    var saveHistory by mutableStateOf(prefs.saveHistory)
        private set

    fun changeSaveHistory(save: Boolean) {
        prefs.saveHistory = save
        saveHistory = save
    }

    /** Continue watching: remember where long videos stopped. */
    var rememberVideos by mutableStateOf(prefs.rememberVideos)
        private set

    fun changeRememberVideos(remember: Boolean) {
        prefs.rememberVideos = remember
        rememberVideos = remember
    }

    /** History older than this is deleted by itself. */
    var autoClear by mutableStateOf(AutoClear.of(prefs.autoClearHistory))
        private set

    fun changeAutoClear(rule: AutoClear) {
        prefs.autoClearHistory = rule.name
        autoClear = rule
    }

    /** How a link from another app (Holt Drop) opens. */
    var outsideLinks by mutableStateOf(LinkOpening.of(prefs.outsideLinks))
        private set

    fun changeOutsideLinks(how: LinkOpening) {
        prefs.outsideLinks = how.name
        outsideLinks = how
    }

    /** On start: the last session's tabs, or the home screen. */
    var restoreSession by mutableStateOf(prefs.restoreSession)
        private set

    fun changeRestoreSession(restore: Boolean) {
        prefs.restoreSession = restore
        restoreSession = restore
    }

    // --- Cursor ---

    var cursorSpeed by mutableFloatStateOf(prefs.cursorSpeed)
        private set

    fun changeCursorSpeed(speed: Float) {
        val v = (Math.round(speed * 10f) / 10f).coerceIn(0.3f, 3f)
        prefs.cursorSpeed = v
        cursorSpeed = v
    }

    var cursorSize by mutableFloatStateOf(prefs.cursorSize)
        private set

    fun changeCursorSize(size: Float) {
        val v = (Math.round(size * 10f) / 10f).coerceIn(CURSOR_SIZE_MIN, CURSOR_SIZE_MAX)
        prefs.cursorSize = v
        cursorSize = v
    }

    // --- Appearance ---

    /** The theme, accent and font chosen (ids; the UI turns them into colors and fonts, see ui/theme). */
    var themeId by mutableStateOf(prefs.themeId)
        private set
    var accent by mutableStateOf(prefs.accent)
        private set
    var fontId by mutableStateOf(prefs.fontId)
        private set

    /** Applies the saved text size on sites (call once at start). */
    fun applyAppearance() {
        engine.runtime.settings.setFontSizeFactor(textSize)
    }

    /** Text size on sites (1 = as the site has it). */
    var textSize by mutableFloatStateOf(prefs.textSize.coerceIn(TEXT_SIZE_MIN, TEXT_SIZE_MAX))
        private set

    fun changeTextSize(size: Float) {
        val v = (Math.round(size * 10f) / 10f).coerceIn(TEXT_SIZE_MIN, TEXT_SIZE_MAX)
        prefs.textSize = v
        textSize = v
        engine.runtime.settings.setFontSizeFactor(v)
    }

    /** Page zoom for sites the user hasn't zoomed themselves. */
    var defaultZoom by mutableFloatStateOf(SiteZooms.clamp(prefs.defaultZoom))
        private set

    /** Set by the app: pages on screen follow a new default zoom. */
    var onDefaultZoom: (Float) -> Unit = {}

    fun changeDefaultZoom(zoom: Float) {
        val v = SiteZooms.clamp(zoom)
        prefs.defaultZoom = v
        defaultZoom = v
        onDefaultZoom(v)
    }

    fun changeTheme(id: String) {
        prefs.themeId = id
        themeId = id
    }

    fun changeAccent(name: String) {
        prefs.accent = name
        accent = name
    }

    fun changeFont(id: String) {
        prefs.fontId = id
        fontId = id
    }

    // --- Home background ---

    var wallpaper by mutableStateOf(prefs.wallpaper)
        private set
    var wallpaperUrl by mutableStateOf(prefs.wallpaperUrl)
        private set
    var wallpaperFile by mutableStateOf(prefs.wallpaperFile)
        private set

    /** Bumped when the picture file is replaced, so the cached image reloads. */
    var wallpaperVersion by mutableIntStateOf(0)
        private set

    fun changeWallpaper(id: String, url: String = wallpaperUrl) {
        prefs.wallpaper = id
        prefs.wallpaperUrl = url
        wallpaper = id
        wallpaperUrl = url
    }

    /**
     * "Use as home background" on an image in a page. A picture from the web is remembered by its
     * address; one opened from a file (a photo sent with Holt Drop) is copied into the app's data,
     * because the opened copy is only temporary.
     */
    fun useImageAsWallpaper(image: String) {
        val path = Uri.parse(image).takeIf { it.scheme == "file" }?.path
        if (path == null) {
            changeWallpaper("url", image)
            toasts.show(R.string.settings_appearance_background_set)
            return
        }
        val target = File(filesDir, "wallpaper_drop.img")
        // A photo can be many megabytes: copied off the main thread, then back on it.
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        Thread {
            val copied = runCatching { File(path).copyTo(target, overwrite = true) }.isSuccess
            main.post {
                if (copied) useWallpaperFile(target.absolutePath)
                else toasts.show(R.string.settings_appearance_picture_failed)
            }
        }.start()
    }

    /** A picture file (from the gallery) becomes the home background. */
    fun useWallpaperFile(path: String) {
        prefs.wallpaperFile = path
        wallpaperFile = path
        wallpaperVersion++
        changeWallpaper("file")
        toasts.show(R.string.settings_appearance_background_updated)
    }

    /**
     * "Christmas vibe": snow on the home screen, snow caps on cards, a hat on the logo. The
     * choice in Settings; it only shows in the season (see [showChristmas]).
     */
    var christmas by mutableStateOf(prefs.christmas)
        private set

    /** The Christmas vibe is on and it's the season for it (read on every look at the home screen). */
    val showChristmas: Boolean get() = christmas && isChristmasSeason(LocalDate.now())

    fun changeChristmas(on: Boolean) {
        prefs.christmas = on
        christmas = on
    }

    /** How links from other apps open (Settings → Sites & data). */
    enum class LinkOpening(@get:StringRes val label: Int) {
        NORMAL(R.string.settings_sites_link_normal),
        INCOGNITO(R.string.settings_sites_link_incognito),
        ASK(R.string.settings_sites_link_ask);

        companion object {
            fun of(name: String) = entries.firstOrNull { it.name == name } ?: ASK
        }
    }

    companion object {
        const val CURSOR_SIZE_MIN = 0.6f
        const val CURSOR_SIZE_MAX = 2.5f
        const val TEXT_SIZE_MIN = 0.5f
        const val TEXT_SIZE_MAX = 1.5f

        /** December 1 to January 7: the Christmas vibe comes on by itself then, and goes away after. */
        fun isChristmasSeason(day: LocalDate): Boolean =
            day.monthValue == 12 || (day.monthValue == 1 && day.dayOfMonth <= 7)
    }
}
