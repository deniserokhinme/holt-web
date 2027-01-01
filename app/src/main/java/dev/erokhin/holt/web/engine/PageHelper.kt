package dev.erokhin.holt.web.engine

import android.util.Log
import java.util.WeakHashMap
import org.json.JSONObject
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension

/**
 * Our own built-in add-on (assets/helper): text selection with the cursor, pasting into the
 * field the user was in, page zoom, and finding the page's video for another player. Each page's content script connects with a message port;
 * this class speaks its protocol, so the rest of the app calls plain functions.
 */
class PageHelper(private val engine: BrowserEngine) {

    interface Listener {
        /** A page finished loading its helper (e.g. to re-apply a zoom). */
        fun onPageReady(session: GeckoSession, host: String) {}

        /** Answer to [finishSelection]. */
        fun onSelectedText(text: String) {}

        /** Answer to [paste]: false when there was no text field to paste into. */
        fun onPasted(ok: Boolean) {}
    }

    var listener: Listener = object : Listener {}

    /** Answers to [media]: the video's state, or null when there's no video it can drive. */
    var mediaListener: (MediaState?) -> Unit = {}

    /** A long video on a tab's page got this far (Continue watching), in any tab. */
    var progressListener: (session: GeckoSession, progress: VideoProgress) -> Unit = { _, _ -> }

    private var extension: WebExtension? = null
    private val ports = WeakHashMap<GeckoSession, WebExtension.Port>()
    private val waiting = WeakHashMap<GeckoSession, Unit>()

    fun install() {
        engine.runtime.webExtensionController.ensureBuiltIn(URL, ID).accept(
            { ext ->
                if (ext != null) {
                    extension = ext
                    (engine.tabs.map { it.session } + waiting.keys).distinct().forEach { attach(it) }
                    waiting.clear()
                }
            },
            { e -> Log.w(TAG, "helper not installed", e) },
        )
    }

    /** Starts listening to [session]'s pages (now, or once the helper is installed). */
    fun attach(session: GeckoSession) {
        val ext = extension ?: run { waiting[session] = Unit; return }
        session.webExtensionController.setMessageDelegate(ext, object : WebExtension.MessageDelegate {
            override fun onConnect(port: WebExtension.Port) {
                ports[session] = port
                port.setDelegate(object : WebExtension.PortDelegate {
                    override fun onPortMessage(message: Any, port: WebExtension.Port) {
                        (message as? JSONObject)?.let { onMessage(session, it) }
                    }

                    override fun onDisconnect(port: WebExtension.Port) {
                        if (ports[session] === port) ports.remove(session)
                    }
                })
            }
        }, PORT_NAME)
    }

    // --- Text selection (positions in GeckoView coordinates) ---

    /** Starts selecting from the long-pressed word. Returns false when the page can't do it. */
    fun beginSelection(viewX: Float, viewY: Float): Boolean = sendPoint("begin", viewX, viewY)

    fun extendSelection(viewX: Float, viewY: Float) {
        sendPoint("extend", viewX, viewY)
    }

    /** The page answers with the text through [Listener.onSelectedText]. */
    fun finishSelection(): Boolean = send(message("finish"))

    fun cancelSelection() {
        send(message("cancel"))
    }

    // --- Other ---

    /** Pastes into the text field the user was last in. Answer through [Listener.onPasted]. */
    fun paste(text: String): Boolean = send(message("paste").put("text", text))

    /** CSS zoom of the whole page (1 = normal). */
    fun setZoom(value: Float, session: GeckoSession = engine.session): Boolean =
        send(message("zoom").put("value", value.toDouble()), session)

    /** Pauses the videos on the page on screen (in every frame). */
    fun pauseVideo(): Boolean = send(message("pause"))

    /** Pauses the videos in every tab (Holt Web left the screen). */
    fun pauseAllVideos() {
        for (session in ports.keys.toList()) send(message("pause"), session)
    }

    /**
     * Plays / pauses ("toggle", or "play" / "pause"), moves ("seek", by [delta] seconds; "seekTo",
     * to [delta] seconds) or just asks about ("state")
     * a video: the full-screen one when [full], else the biggest one on screen, playing first.
     */
    fun media(action: String, delta: Double = 0.0, full: Boolean = true): Boolean =
        send(message("media").put("action", action).put("delta", delta).put("full", full))

    /** Moves the video that last reported its progress to [seconds] and plays it. */
    fun resume(seconds: Double): Boolean = send(message("resume").put("time", seconds))

    private fun onMessage(session: GeckoSession, msg: JSONObject) {
        when (msg.optString("type")) {
            "ready" -> listener.onPageReady(session, msg.optString("host"))
            "selection" -> listener.onSelectedText(msg.optString("text").trim())
            "pasted" -> listener.onPasted(msg.optBoolean("ok"))
            "video" -> onVideo(session, msg)
            "has-video" -> engine.tabs.firstOrNull { it.session === session }?.hasVideo = true
            "media-state" -> if (session === engine.session) mediaListener(
                if (msg.optBoolean("none")) null
                else MediaState(msg.optBoolean("paused"), msg.optDouble("time", 0.0), msg.optDouble("duration", 0.0)),
            )
            "video-progress" -> progressListener(
                session,
                VideoProgress(msg.optDouble("time", 0.0), msg.optDouble("duration", 0.0), msg.optBoolean("playing")),
            )
        }
    }

    /**
     * The page played or downloaded a video. The tab keeps one: the first playlist found (players
     * fetch the main one, with every quality, before the others), otherwise the latest file.
     */
    private fun onVideo(session: GeckoSession, msg: JSONObject) {
        val tab = engine.tabs.firstOrNull { it.session === session } ?: return
        val url = msg.optString("url").takeIf { it.startsWith("http") } ?: return
        val found = FoundVideo(url, msg.optString("kind", "file"), msg.optString("title"), tab.url)
        val old = tab.video
        if (old == null || (!old.isPlaylist && (found.isPlaylist || found.url != old.url))) tab.video = found
    }

    private fun sendPoint(type: String, viewX: Float, viewY: Float): Boolean {
        val p = engine.viewToClient(viewX, viewY)
        return send(message(type).put("x", p.x.toDouble()).put("y", p.y.toDouble()))
    }

    private fun message(type: String) = JSONObject().put("type", type)

    private fun send(json: JSONObject, session: GeckoSession = engine.session): Boolean {
        val port = ports[session] ?: return false
        return runCatching { port.postMessage(json); true }.getOrDefault(false)
    }

    /** The video after a [media] command; [duration] is 0 for live streams. */
    data class MediaState(val paused: Boolean, val time: Double, val duration: Double)

    /** How far a long video got, in seconds. */
    data class VideoProgress(val time: Double, val duration: Double, val playing: Boolean)

    companion object {
        /** The helper's add-on id (hidden from the add-ons list). */
        const val ID = "helper@holtweb.dev"
        private const val URL = "resource://android/assets/helper/"
        private const val PORT_NAME = "holtweb"
        private const val TAG = "HoltHelper"
    }
}
