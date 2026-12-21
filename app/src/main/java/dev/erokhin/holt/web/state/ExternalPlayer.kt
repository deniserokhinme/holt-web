package dev.erokhin.holt.web.state

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.net.toUri
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.engine.BrowserEngine
import dev.erokhin.holt.web.engine.FoundVideo
import dev.erokhin.holt.web.engine.PageHelper

/**
 * Hands what's playing to another app. Two cases:
 * - The page (or a video embedded in it) belongs to a site with its own app, i.e. an app other
 *   than a browser opens its address: YouTube, SmartTube, Twitch, … Android shows the apps to choose
 *   from (with "Always"). Nothing site-specific here: the installed apps say what they open.
 * - The site plays a video from an address a player can open (a file, an HLS / DASH playlist):
 *   VLC, MX Player, Kodi, Just Player, …
 * The page's own player is paused.
 */
class ExternalPlayer(
    private val context: Context,
    private val engine: BrowserEngine,
    private val helper: PageHelper,
    private val toasts: Toaster,
) {
    private val pm = context.packageManager

    /** What another app could play on the page on screen; null = nothing. */
    val video: FoundVideo?
        get() {
            val tab = engine.current
            // Only pages with a video: plenty of sites have an app (maps, social networks, …).
            if (tab.hasPage && tab.hasVideo && appsFor(tab.url).isNotEmpty()) {
                return FoundVideo(tab.url, LINK, tab.title, tab.url)
            }
            return tab.video?.takeIf { it.kind != LINK || appsFor(it.url).isNotEmpty() }
        }

    /** What the button says: the app's name when only one app opens the page. */
    fun label(v: FoundVideo): String {
        val res = toasts.res()
        if (v.kind != LINK) return res.getString(R.string.player_play_elsewhere)
        val app = appsFor(v.url).singleOrNull() ?: return res.getString(R.string.player_open_in_app)
        return res.getString(R.string.player_open_in, app)
    }

    /** Plays [video] (or one with this [url], e.g. from the long-press menu) in another app. */
    fun play(video: FoundVideo? = this.video, url: String? = null) {
        val v = url?.let { FoundVideo(it, kindOf(it), engine.current.title, engine.current.url) }
            ?: video ?: return toasts.show(R.string.player_no_video)
        val started = when (v.kind) {
            LINK -> openInApp(v.url)
            // The exact type first (players list what they handle), then any video player.
            "file" -> open(v, "video/*")
            else -> open(v, mimeOf(v.kind)) || open(v, "video/*")
        }
        when {
            started -> helper.pauseVideo()
            v.kind == LINK -> toasts.show(R.string.player_no_app)
            else -> toasts.show(R.string.player_no_player)
        }
    }

    private fun open(v: FoundVideo, mime: String): Boolean = start(
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(v.url.toUri(), mime)
            // The name to show: VLC, MX Player, Just Player and others read "title".
            .putExtra("title", v.title.ifBlank { v.url.substringAfterLast('/').substringBefore('?') })
            // Servers that only serve their own pages: MX Player sends these headers.
            .putExtra("headers", arrayOf("Referer", v.page)),
    )

    /** The page's address, to the apps that open it, but not to browsers (Holt Web is one). */
    private fun openInApp(url: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Android picks among the apps (not browsers), with "Always".
            return start(intent.addFlags(Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER))
        }
        val apps = handlers(url) - browsers()
        return when {
            apps.isEmpty() -> false
            apps.size == 1 -> start(intent.setComponent(apps.first()))
            else -> start(
                Intent.createChooser(intent, toasts.res().getString(R.string.player_open_with))
                    .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, browsers().toTypedArray()),
            )
        }
    }

    private fun start(intent: Intent): Boolean {
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    // --- Which apps open an address (asked once per address: the UI reads it while drawing) ---

    private val appsByUrl = object : LinkedHashMap<String, List<String>>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<String>>) = size > 50
    }

    /** Names of the apps (not browsers) that open [url]. */
    private fun appsFor(url: String): List<String> = appsByUrl.getOrPut(url) {
        if (!url.startsWith("http")) return@getOrPut emptyList()
        val browsers = browsers()
        handlers(url).filter { it !in browsers }.distinctBy { it.packageName }.mapNotNull { c ->
            runCatching { pm.getApplicationLabel(pm.getApplicationInfo(c.packageName, 0)).toString() }.getOrNull()
        }
    }

    private fun handlers(url: String): Set<ComponentName> =
        pm.queryIntentActivities(
            Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE),
            PackageManager.MATCH_DEFAULT_ONLY,
        ).map { ComponentName(it.activityInfo.packageName, it.activityInfo.name) }.toSet()

    /** Apps that open any web address: browsers (this one too). */
    private var browserSet: Set<ComponentName>? = null

    private fun browsers(): Set<ComponentName> =
        browserSet ?: (handlers("https://example.com/") + ComponentName(context, dev.erokhin.holt.web.MainActivity::class.java))
            .also { browserSet = it }

    private companion object {
        /** A page address that an app opens (not a stream). */
        const val LINK = "link"

        fun mimeOf(kind: String) = when (kind) {
            "hls" -> "application/x-mpegURL"
            "dash" -> "application/dash+xml"
            else -> "video/*"
        }

        fun kindOf(url: String): String {
            val path = url.substringBefore('?').substringBefore('#').lowercase()
            return when {
                path.endsWith(".m3u8") -> "hls"
                path.endsWith(".mpd") -> "dash"
                else -> "file"
            }
        }
    }
}
