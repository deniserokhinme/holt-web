package dev.erokhin.holt.web.data

import androidx.annotation.StringRes
import dev.erokhin.holt.web.R
import org.json.JSONArray
import org.json.JSONObject

/** What drives the cursor: a real remote, or a remote app on a phone (only instant taps, no hold). */
enum class ControllerKind(@get:StringRes val label: Int, @get:StringRes val note: Int) {
    REMOTE(R.string.controllers_remote, R.string.controllers_remote_note),
    PHONE(R.string.controllers_phone, R.string.controllers_phone_note),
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
