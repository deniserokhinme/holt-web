package dev.erokhin.holt.web.data

import dev.erokhin.holt.web.i18n.Texts
import org.json.JSONArray
import org.json.JSONObject

/** What drives the cursor: a real remote, or a remote app on a phone (only instant taps, no hold). */
enum class ControllerKind {
    REMOTE,
    PHONE;

    fun label(s: Texts.Controllers): String = if (this == REMOTE) s.remote else s.phone

    fun note(s: Texts.Controllers): String = if (this == REMOTE) s.remoteNote else s.phoneNote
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
