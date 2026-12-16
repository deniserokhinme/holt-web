package dev.erokhin.holt.web.data

import android.content.ContentValues
import android.content.Context
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class PageEntry(val url: String, val title: String, val time: Long)

/** Where a video on [url] stopped: [position] of [duration] seconds, at [time] (ms). */
data class WatchEntry(val url: String, val title: String, val position: Double, val duration: Double, val time: Long) {
    val fraction: Float get() = if (duration > 0) (position / duration).toFloat().coerceIn(0f, 1f) else 0f
}

/**
 * History and likes in a local SQLite database. The data is small, so everything is synchronous.
 */
class Store(context: Context) : SQLiteOpenHelper(context, "holtweb.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE history (id INTEGER PRIMARY KEY AUTOINCREMENT, url TEXT NOT NULL, " +
                "title TEXT NOT NULL, time INTEGER NOT NULL)"
        )
        db.execSQL("CREATE INDEX history_time ON history(time)")
        db.execSQL(
            "CREATE TABLE likes (url TEXT PRIMARY KEY, title TEXT NOT NULL, time INTEGER NOT NULL)"
        )
        createWatching(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createWatching(db)
    }

    /** Version 2: Continue watching. */
    private fun createWatching(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS watching (url TEXT PRIMARY KEY, title TEXT NOT NULL, " +
                "position REAL NOT NULL, duration REAL NOT NULL, time INTEGER NOT NULL)"
        )
    }

    /** Visiting the same address again within 30 minutes updates its entry instead of adding a duplicate. */
    fun addVisit(url: String, title: String) {
        val now = System.currentTimeMillis()
        val db = writableDatabase
        db.rawQuery("SELECT id, url, time FROM history ORDER BY time DESC LIMIT 1", null).use { c ->
            if (c.moveToFirst() && c.getString(1) == url && now - c.getLong(2) < 30 * 60_000L) {
                val cv = ContentValues().apply {
                    put("time", now)
                    if (title.isNotBlank()) put("title", title)
                }
                db.update("history", cv, "id = ?", arrayOf(c.getLong(0).toString()))
                return
            }
        }
        db.insert("history", null, ContentValues().apply {
            put("url", url)
            put("title", title.ifBlank { url })
            put("time", now)
        })
    }

    fun updateTitle(url: String, title: String) {
        if (title.isBlank()) return
        writableDatabase.execSQL(
            "UPDATE history SET title = ? WHERE id = (SELECT id FROM history WHERE url = ? ORDER BY time DESC LIMIT 1)",
            arrayOf(title, url)
        )
        writableDatabase.execSQL("UPDATE likes SET title = ? WHERE url = ?", arrayOf(title, url))
    }

    fun history(query: String = "", since: Long = 0L, limit: Int = 500): List<PageEntry> {
        val q = "%${query.trim()}%"
        return readableDatabase.rawQuery(
            "SELECT url, title, time FROM history WHERE time >= ? AND (url LIKE ? OR title LIKE ?) " +
                "ORDER BY time DESC LIMIT ?",
            arrayOf(since.toString(), q, q, limit.toString())
        ).use { c ->
            buildList { while (c.moveToNext()) add(PageEntry(c.getString(0), c.getString(1), c.getLong(2))) }
        }
    }

    /** The latest unique addresses, for the home screen and the quick panel. */
    fun recent(limit: Int): List<PageEntry> {
        val seen = HashSet<String>()
        return history(limit = limit * 4).filter { seen.add(it.url) }.take(limit)
    }

    fun deleteVisit(entry: PageEntry) {
        writableDatabase.delete("history", "url = ? AND time = ?", arrayOf(entry.url, entry.time.toString()))
    }

    /** Deletes the visits since [since] (0: all of them). Returns how many there were. */
    fun clearHistory(since: Long = 0L): Int =
        writableDatabase.delete("history", "time >= ?", arrayOf(since.toString()))

    /** Deletes the visits older than [before] (auto clear). Returns how many there were. */
    fun clearHistoryBefore(before: Long): Int =
        writableDatabase.delete("history", "time < ?", arrayOf(before.toString()))

    /** How many visits there are since [since]. */
    fun countHistory(since: Long): Int =
        DatabaseUtils.queryNumEntries(readableDatabase, "history", "time >= ?", arrayOf(since.toString())).toInt()

    fun likes(query: String = ""): List<PageEntry> {
        val q = "%${query.trim()}%"
        return readableDatabase.rawQuery(
            "SELECT url, title, time FROM likes WHERE url LIKE ? OR title LIKE ? ORDER BY time DESC",
            arrayOf(q, q)
        ).use { c ->
            buildList { while (c.moveToNext()) add(PageEntry(c.getString(0), c.getString(1), c.getLong(2))) }
        }
    }

    // --- Continue watching ---

    fun saveWatching(url: String, title: String, position: Double, duration: Double, time: Long = System.currentTimeMillis()) {
        writableDatabase.insertWithOnConflict("watching", null, ContentValues().apply {
            put("url", url)
            put("title", title.ifBlank { url })
            put("position", position)
            put("duration", duration)
            put("time", time)
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun watching(url: String): WatchEntry? =
        readableDatabase.rawQuery(
            "SELECT url, title, position, duration, time FROM watching WHERE url = ?", arrayOf(url)
        ).use { c -> if (c.moveToFirst()) c.watchEntry() else null }

    /** The latest first. */
    fun watchingList(limit: Int = 20): List<WatchEntry> =
        readableDatabase.rawQuery(
            "SELECT url, title, position, duration, time FROM watching ORDER BY time DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c -> buildList { while (c.moveToNext()) add(c.watchEntry()) } }

    fun deleteWatching(url: String) {
        writableDatabase.delete("watching", "url = ?", arrayOf(url))
    }

    fun clearWatching(): Int = writableDatabase.delete("watching", null, null)

    private fun android.database.Cursor.watchEntry() =
        WatchEntry(getString(0), getString(1), getDouble(2), getDouble(3), getLong(4))

    fun isLiked(url: String): Boolean =
        readableDatabase.rawQuery("SELECT 1 FROM likes WHERE url = ?", arrayOf(url)).use { it.moveToFirst() }

    fun setLiked(url: String, title: String, liked: Boolean) {
        if (liked) {
            writableDatabase.insertWithOnConflict("likes", null, ContentValues().apply {
                put("url", url)
                put("title", title.ifBlank { url })
                put("time", System.currentTimeMillis())
            }, SQLiteDatabase.CONFLICT_REPLACE)
        } else {
            writableDatabase.delete("likes", "url = ?", arrayOf(url))
        }
    }
}
