package dev.erokhin.holt.web.state

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import dev.erokhin.holt.web.data.PageEntry
import dev.erokhin.holt.web.data.Store
import dev.erokhin.holt.web.data.Thumbnails
import dev.erokhin.holt.web.R
import java.util.Calendar

/** How far back Clear history goes. */
enum class HistorySpan(@get:StringRes val label: Int) {
    TODAY(R.string.history_span_today),
    WEEK(R.string.history_span_week),
    MONTH(R.string.history_span_month),
    ALL(R.string.history_span_all);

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
}

private const val DAY_MS = 24 * 60 * 60 * 1000L

/**
 * Auto clear: history older than [days] goes by itself (Settings → Sites & data, Clear history).
 * [ON_CLOSE] deletes all of it when Holt Web closes.
 */
enum class AutoClear(val days: Int, @get:StringRes val label: Int) {
    OFF(0, R.string.history_auto_never),
    ON_CLOSE(0, R.string.history_auto_on_close),
    DAY(1, R.string.history_auto_day),
    WEEK(7, R.string.history_auto_week),
    MONTH(30, R.string.history_auto_month);

    companion object {
        fun of(name: String) = entries.firstOrNull { it.name == name } ?: OFF
    }
}

/**
 * History and likes. Lists read through here observe [historyVersion] or [likesVersion], so they
 * reload after changes to theirs (a visit doesn't reload the likes, nor a like the history).
 */
class Library(private val store: Store, private val toasts: Toaster, val thumbnails: Thumbnails) {
    /** Bumped whenever the history changes. */
    var historyVersion by mutableIntStateOf(0)
        private set

    /** Bumped whenever the likes change. */
    var likesVersion by mutableIntStateOf(0)
        private set

    /** Changes with either, for a screen showing both. */
    val version: Int get() = historyVersion + likesVersion

    init {
        // Pictures of pages unliked while a delete didn't get through (Holt Web was closed).
        thumbnails.keepOnly(store.likes().map { it.url })
    }

    /** Settings → Sites & data → Save history; when false, visits aren't written down. */
    var keepHistory: () -> Boolean = { true }

    /** Settings → Sites & data → Clear automatically. */
    var autoClearRule: () -> AutoClear = { AutoClear.OFF }

    /** The whole history went (by hand, or when Holt Web closes): what else remembers sites goes too. */
    var onAllCleared: () -> Unit = {}

    /** When [autoClear] last ran (ms); it runs at start, on a change, and then at most hourly. */
    private var lastAutoClear = 0L

    /**
     * Deletes the visits older than the auto clear rule allows. Returns how many went.
     * [sessionEnd]: Holt Web is closing, or starting after it was closed (a TV often kills it
     * without a proper close), which is when [AutoClear.ON_CLOSE] clears everything.
     */
    fun autoClear(now: Long = System.currentTimeMillis(), sessionEnd: Boolean = false): Int {
        lastAutoClear = now
        val deleted = when (val rule = autoClearRule()) {
            AutoClear.OFF -> return 0
            AutoClear.ON_CLOSE -> if (sessionEnd) store.clearHistory().also { onAllCleared() } else return 0
            else -> store.clearHistoryBefore(now - rule.days * DAY_MS)
        }
        if (deleted > 0) historyVersion++
        return deleted
    }

    fun history(query: String = "", since: Long = 0L): List<PageEntry> {
        historyVersion
        return store.history(query, since)
    }

    fun likes(query: String = ""): List<PageEntry> {
        likesVersion
        return store.likes(query)
    }

    fun recent(limit: Int): List<PageEntry> {
        historyVersion
        return store.recent(limit)
    }

    fun isLiked(url: String): Boolean {
        likesVersion
        return url.isNotBlank() && store.isLiked(url)
    }

    fun setLiked(url: String, title: String, liked: Boolean) {
        store.setLiked(url, title.ifBlank { url }, liked)
        if (!liked) thumbnails.delete(url)
        likesVersion++
    }

    /** Like / unlike a page and say so. */
    fun toggleLike(url: String, title: String) {
        val now = !isLiked(url)
        setLiked(url, title, now)
        toasts.show(if (now) R.string.history_like_added else R.string.history_like_removed)
    }

    fun likeLink(url: String, title: String) {
        setLiked(url, title, true)
        toasts.show(R.string.history_like_added)
    }

    fun deleteVisit(entry: PageEntry) {
        store.deleteVisit(entry)
        historyVersion++
    }

    /** Deletes the history of the last [span] (likes stay). Returns how many visits went. */
    fun clearHistory(span: HistorySpan = HistorySpan.ALL): Int {
        val deleted = store.clearHistory(span.since())
        if (span == HistorySpan.ALL) onAllCleared()
        historyVersion++
        return deleted
    }

    /** How many visits [clearHistory] would delete. */
    fun historyCount(span: HistorySpan): Int {
        historyVersion
        return store.countHistory(span.since())
    }

    fun recordVisit(url: String) {
        if (!keepHistory()) return
        if (url.isBlank() || url.startsWith("about:") || url.startsWith("moz-extension:")) return
        // The title arrives later in recordTitle.
        store.addVisit(url, "")
        historyVersion++
        // The TV may stay on for days: keep the rule going while browsing too.
        if (System.currentTimeMillis() - lastAutoClear > 60 * 60 * 1000L) autoClear()
    }

    fun recordTitle(url: String, title: String) {
        if (url.isBlank() || url.startsWith("about:")) return
        if (store.updateTitle(url, title)) likesVersion++
        historyVersion++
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
