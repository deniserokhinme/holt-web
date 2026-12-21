package dev.erokhin.holt.web.data

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Page zoom per site, kept across restarts. A site without its own zoom gets [default]
 * (Settings → Appearance); zooming a site back to the default forgets its own.
 * Stored as "host=1.2;other=0.8". The list of sites is part of the history: while history isn't
 * saved ([keep] false) zooms last only until the app closes, and clearing the history clears it.
 */
class SiteZooms(
    saved: String,
    private val save: (String) -> Unit,
    var default: Float = 1f,
    private val keep: () -> Boolean = { true },
) {
    private val byHost = LinkedHashMap<String, Float>()

    init {
        saved.split(';').forEach { part ->
            val host = part.substringBefore('=', "")
            val zoom = part.substringAfter('=', "").toFloatOrNull()
            if (host.isNotBlank() && zoom != null) byHost[host] = clamp(zoom)
        }
    }

    fun of(host: String): Float = byHost[host] ?: default

    /** The site's own zoom, or null when it follows the default. */
    fun own(host: String): Float? = byHost[host]

    /** Sets the site's zoom (rounded to 10 %); returns what it became. */
    fun set(host: String, zoom: Float): Float {
        val z = clamp(zoom)
        if (host.isBlank()) return z
        val before = byHost[host]
        if (z == default) byHost.remove(host) else if (before != z) {
            // Most recent last; the oldest go when there are too many.
            byHost.remove(host)
            byHost[host] = z
            while (byHost.size > MAX_SITES) byHost.remove(byHost.keys.first())
        }
        if (before != byHost[host] && keep()) save(encode())
        return z
    }

    /** Forgets every site's zoom. */
    fun clear() {
        byHost.clear()
        save("")
    }

    /** Back to the default zoom. */
    fun reset(host: String): Float = set(host, default)

    private fun encode(): String =
        byHost.entries.joinToString(";") { (host, z) -> host + "=" + String.format(Locale.ROOT, "%.1f", z) }

    companion object {
        const val MIN = 0.5f
        const val MAX = 2f
        const val MAX_SITES = 500

        /** Within [MIN] … [MAX], in steps of 10 %. */
        fun clamp(zoom: Float): Float = ((zoom * 10f).roundToInt() / 10f).coerceIn(MIN, MAX)
    }
}
