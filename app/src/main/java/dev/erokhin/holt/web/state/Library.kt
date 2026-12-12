package dev.erokhin.holt.web.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import dev.erokhin.holt.web.data.PageEntry
import dev.erokhin.holt.web.data.Store
import dev.erokhin.holt.web.data.Thumbnails
import java.util.Calendar

/** How far back Clear history goes. */
enum class HistorySpan(val label: String) {
    TODAY("Today"),
    WEEK("Last 7 days"),
    MONTH("Last 30 days"),
    ALL("All history");

    /** The earliest time it covers (ms). */
    fun since(now: Long = System.currentTimeMillis()): Long = when (this) {
        TODAY -> Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        WEEK -> now - 7 * DAY_MS
        MONTH -> now - 30 * DAY_MS
        ALL -> 0L
    }

    private companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}

/**
 * History and likes. Lists read through here observe [version], so they reload after changes.
 */
class Library(private val store: Store, private val toasts: Toaster, val thumbnails: Thumbnails) {
    /** Bumped whenever history or likes change. */
    var version by mutableIntStateOf(0)
        private set

    /** Settings → Sites & data → Save history; when false, visits aren't written down. */
    var keepHistory: () -> Boolean = { true }

    fun history(query: String = "", since: Long = 0L): List<PageEntry> {
        version
        return store.history(query, since)
    }

    fun likes(query: String = ""): List<PageEntry> {
        version
        return store.likes(query)
    }

    fun recent(limit: Int): List<PageEntry> {
        version
        return store.recent(limit)
    }

    fun isLiked(url: String): Boolean {
        version
        return url.isNotBlank() && store.isLiked(url)
    }

    fun setLiked(url: String, title: String, liked: Boolean) {
        store.setLiked(url, title.ifBlank { url }, liked)
        if (!liked) thumbnails.delete(url)
        version++
    }

    /** Like / unlike a page and say so. */
    fun toggleLike(url: String, title: String) {
        val now = !store.isLiked(url)
        setLiked(url, title, now)
        toasts.show(if (now) "Added to likes" else "Removed from likes")
    }

    fun likeLink(url: String, title: String) {
        setLiked(url, title, true)
        toasts.show("Added to likes")
    }

    fun deleteVisit(entry: PageEntry) {
        store.deleteVisit(entry)
        version++
    }

    /** Deletes the history of the last [span] (likes stay). Returns how many visits went. */
    fun clearHistory(span: HistorySpan = HistorySpan.ALL): Int {
        val deleted = store.clearHistory(span.since())
        version++
        return deleted
    }

    /** How many visits [clearHistory] would delete. */
    fun historyCount(span: HistorySpan): Int {
        version
        return store.countHistory(span.since())
    }

    fun recordVisit(url: String) {
        if (!keepHistory()) return
        if (url.isBlank() || url.startsWith("about:") || url.startsWith("moz-extension:")) return
        // The title arrives later in recordTitle.
        store.addVisit(url, "")
        version++
    }

    fun recordTitle(url: String, title: String) {
        if (url.isBlank() || url.startsWith("about:")) return
        store.updateTitle(url, title)
        version++
    }

    /** History and likes matching what's typed in the address bar. */
    fun suggestions(query: String, limit: Int = 7): List<PageEntry> {
        val q = query.trim()
        if (q.isEmpty()) return store.recent(limit)
        val seen = HashSet<String>()
        return (store.likes(q) + store.history(q, limit = 60))
            .filter { seen.add(it.url) }
            .take(limit)
    }
}
