package dev.erokhin.holt.web.data

import org.json.JSONArray
import org.json.JSONObject

/** What drives the cursor: a real remote, or a remote app on a phone (only instant taps, no hold). */
enum class ControllerKind(val label: String, val note: String) {
    REMOTE("Remote", "quick presses are small steps, hold to speed up"),
    PHONE("Phone app", "quick taps and swipes speed up the cursor"),
}

/** A device that sent arrows: [key] is the system's id for it (stays across restarts). */
data class Controller(val key: String, val name: String, val kind: ControllerKind)

/** The known controllers, as saved in [Prefs.controllers] (a JSON list). */
object ControllerList {
    fun decode(raw: String): List<Controller> = runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { i ->
            val o = array.getJSONObject(i)
            val kind = ControllerKind.entries.firstOrNull { it.name == o.optString("kind") } ?: return@mapNotNull null
            Controller(o.getString("key"), o.optString("name"), kind)
        }
    }.getOrDefault(emptyList())

    fun encode(list: List<Controller>): String = JSONArray(
        list.map { JSONObject().put("key", it.key).put("name", it.name).put("kind", it.kind.name) },
    ).toString()
}
