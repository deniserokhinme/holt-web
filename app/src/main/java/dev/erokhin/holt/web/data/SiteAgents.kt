package dev.erokhin.holt.web.data

/**
 * Sites that are told the browser is Chrome (Site settings), kept across restarts: a few insist on
 * Chrome and turn Firefox away, or give it a broken page. Every other site is told the truth
 * (Firefox, desktop or mobile as the tab is). A site is its main domain: "www.site.com",
 * "login.site.com" and "m.site.com" are all "site.com". Stored as "site;other". An incognito tab's
 * choice lasts only until the app closes. It's a setting, not history: clearing the history keeps it.
 */
class SiteAgents(saved: String, private val save: (String) -> Unit) {
    private val sites = LinkedHashSet<String>()
    private val incognitoSites = HashSet<String>()

    init {
        saved.split(';').filter { it.isNotBlank() }.forEach { sites += siteOf(it) }
    }

    fun isChrome(host: String, incognito: Boolean = false): Boolean {
        val site = siteOf(host)
        return site in sites || (incognito && site in incognitoSites)
    }

    fun set(host: String, chrome: Boolean, incognito: Boolean = false) {
        val site = siteOf(host)
        if (site.isBlank()) return
        if (incognito) {
            if (chrome) incognitoSites += site else {
                incognitoSites -= site
                // Chrome from a normal tab: back to Firefox here too.
                if (sites.remove(site)) save(encode())
            }
            return
        }
        val changed = if (chrome) {
            // Most recent last; the oldest go when there are too many.
            sites.remove(site)
            sites.add(site).also { while (sites.size > MAX_SITES) sites.remove(sites.first()) }
        } else sites.remove(site)
        if (changed) save(encode())
    }

    private fun encode(): String = sites.joinToString(";")

    companion object {
        const val MAX_SITES = 500

        /** Second-level names under a country's domain: "bbc.co.uk" is a site, "co.uk" isn't. */
        private val SECOND_LEVEL = setOf("co", "com", "net", "org", "gov", "ac", "edu", "or", "ne", "go", "ltd", "me", "gob", "spb", "msk")

        /** Hosting where every name is someone else's site: "me.github.io" is a site of its own. */
        private val SHARED = setOf(
            "github.io", "blogspot.com", "herokuapp.com", "vercel.app", "pages.dev", "netlify.app",
            "web.app", "firebaseapp.com", "appspot.com", "gitlab.io",
        )

        /**
         * The main domain of [host] ("login.site.com" → "site.com", "news.bbc.co.uk" → "bbc.co.uk").
         * An address (IP) or a single name stays as it is.
         */
        fun siteOf(host: String): String {
            val h = host.lowercase().trimEnd('.').removePrefix("www.")
            if (h.isEmpty() || h.all { it.isDigit() || it == '.' } || ':' in h) return h
            val parts = h.split('.')
            if (parts.size <= 2) return h
            val two = parts.takeLast(2).joinToString(".")
            val keep = if (two in SHARED || (parts.last().length == 2 && parts[parts.size - 2] in SECOND_LEVEL)) 3 else 2
            return parts.takeLast(keep).joinToString(".")
        }

        /**
         * Chrome's User Agent for a [desktop] or mobile site, as Chrome sends it now (reduced: the
         * version's major only). On the system the page sees anyway (navigator.platform: Linux or
         * Android), so only the engine tells it apart.
         */
        fun chrome(desktop: Boolean, major: Int): String =
            if (desktop) "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$major.0.0.0 Safari/537.36"
            else "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$major.0.0.0 Mobile Safari/537.36"

        /** Chrome 158 was the stable one by 18 December 2026 (UTC). */
        private const val CHROME_158_MS = 1_797_552_000_000L

        /**
         * A new Chrome comes every 4 weeks, but a release or two a year are skipped for holidays:
         * one every 30 days falls a little behind, never ahead. A version a step old no site minds;
         * one that doesn't exist yet looks like a bot.
         */
        private const val STEP_MS = 30L * 24 * 60 * 60 * 1000

        /** The stable Chrome at [timeMs], counted from its release schedule: current even when the app isn't. */
        fun chromeMajorAt(timeMs: Long): Int = 158 + maxOf(0L, (timeMs - CHROME_158_MS) / STEP_MS).toInt()
    }
}
