package dev.erokhin.holt.web.state

import android.os.Handler
import android.os.Looper
import android.util.Log
import dev.erokhin.holt.web.engine.BrowserEngine
import java.io.File
import java.util.concurrent.Executors
import org.json.JSONArray
import org.json.JSONObject

/**
 * Keeps the open tabs in a file, so the next start can bring them back
 * (Settings → Sites & data → When Holt Web starts). Saved always, restored only when chosen.
 */
class SessionKeeper(private val engine: BrowserEngine, filesDir: File) {
    private val file = File(filesDir, "session.json")
    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private val saveTask = Runnable { saveNow() }

    /** What the file holds already (as far as this run knows): the same again isn't written. */
    private var written: String? = null

    /** Something changed: save in a moment (pages report changes in bursts). */
    fun scheduleSave() {
        main.removeCallbacks(saveTask)
        main.postDelayed(saveTask, SAVE_DELAY_MS)
    }

    /** The app goes to the background (it may never come back): save right away. */
    fun saveNow() {
        main.removeCallbacks(saveTask)
        val (tabs, current) = engine.savedTabs()
        val json = JSONObject()
            .put("current", current)
            .put("tabs", JSONArray().apply {
                tabs.forEach { t ->
                    put(JSONObject().apply {
                        put("url", t.url)
                        put("title", t.title)
                        t.desktop?.let { put("desktop", it) }
                        t.state?.let { put("state", it) }
                    })
                }
            })
            .toString()
        if (json == written) return
        written = json
        io.execute {
            runCatching {
                val tmp = File(file.parentFile, file.name + ".tmp")
                tmp.writeText(json)
                tmp.renameTo(file)
            }.onFailure { Log.w(TAG, "session not saved", it) }
        }
    }

    /** Opens the last session's tabs. Returns false when there was nothing to bring back. */
    fun restore(): Boolean {
        val json = runCatching { JSONObject(file.readText()) }.getOrNull() ?: return false
        val array = json.optJSONArray("tabs") ?: return false
        val tabs = (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            val url = o.optString("url").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            BrowserEngine.SavedTab(
                url = url,
                title = o.optString("title"),
                desktop = if (o.has("desktop")) o.optBoolean("desktop") else null,
                state = o.optString("state").takeIf { it.isNotBlank() },
            )
        }
        if (tabs.isEmpty()) return false
        engine.restoreTabs(tabs, json.optInt("current"))
        return true
    }

    private companion object {
        const val SAVE_DELAY_MS = 1_500L
        const val TAG = "HoltSession"
    }
}
