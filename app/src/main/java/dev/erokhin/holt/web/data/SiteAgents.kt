package dev.erokhin.holt.web.data

/**
 * Sites that are told the browser is Chrome (Site settings), kept across restarts: a few insist on
 * Chrome and turn Firefox away, or give it a broken page. Every other site is told the truth
 * (Firefox, desktop or mobile as the tab is). Stored as "host;other". An incognito tab's choice
 * lasts only until the app closes. Clearing the history clears it, as it lists sites visited.
 */
class SiteAgents(saved: String, private val save: (String) -> Unit) {
    private val hosts = LinkedHashSet<String>()
    private val incognitoHosts = HashSet<String>()

    init {
        saved.split(';').filter { it.isNotBlank() }.forEach { hosts += it }
    }

    fun isChrome(host: String, incognito: Boolean = false): Boolean =
        host in hosts || (incognito && host in incognitoHosts)

    fun set(host: String, chrome: Boolean, incognito: Boolean = false) {
        if (host.isBlank()) return
        if (incognito) {
            if (chrome) incognitoHosts += host else {
                incognitoHosts -= host
                // Chrome from a normal tab: back to Firefox here too.
                if (hosts.remove(host)) save(encode())
            }
            return
        }
        val changed = if (chrome) {
            // Most recent last; the oldest go when there are too many.
            hosts.remove(host)
            hosts.add(host).also { while (hosts.size > MAX_SITES) hosts.remove(hosts.first()) }
        } else hosts.remove(host)
        if (changed) save(encode())
    }

    fun clear() {
        hosts.clear()
        incognitoHosts.clear()
        save("")
    }

    private fun encode(): String = hosts.joinToString(";")

    companion object {
        const val MAX_SITES = 500

        /**
         * Chrome's User Agent for a [desktop] or mobile site, as Chrome sends it now (reduced: the
         * version's major only). [major]: about the same age as our engine, so no site calls it old.
         */
        fun chrome(desktop: Boolean, major: Int): String =
            if (desktop) "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$major.0.0.0 Safari/537.36"
            else "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$major.0.0.0 Mobile Safari/537.36"

        /**
         * Chrome's version of the same age as Firefox [geckoMajor] (both ship every 4 weeks;
         * Firefox 133 came out with Chrome 131).
         */
        fun chromeMajorFor(geckoMajor: Int): Int = geckoMajor - 2
    }
}
