package dev.erokhin.holt.web.state

import dev.erokhin.holt.web.data.DownloadNames
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.webkit.MimeTypeMap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.data.DownloadFiles
import dev.erokhin.holt.web.data.SavedFile
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoWebExecutor
import org.mozilla.geckoview.WebRequest
import org.mozilla.geckoview.WebResponse
import java.util.concurrent.Executors

/**
 * Files from sites: whatever the engine doesn't show itself (an APK, an archive, a PDF, …) and
 * "Download link" / "Save image" from the long-press menu. They go to the TV's Download folder
 * ([DownloadFiles]). The Downloads screen lists them: open (Android asks with which app), delete,
 * cancel. Nothing opens by itself: a site can start a download without being asked.
 */
class Downloads(
    host: Context,
    private val runtime: GeckoRuntime,
    private val toasts: Toaster,
) {
    /** The app's, so running downloads don't keep a closed activity alive. */
    private val context: Context = host.applicationContext

    enum class Status { RUNNING, FAILED, CANCELLED }

    /** A download of this run that isn't a finished file (yet). [id]: unique in this run (list keys). */
    class Item(val id: Long, name: String, val mime: String, val total: Long) {
        var name by mutableStateOf(name)
            internal set
        var received by mutableLongStateOf(0L)
            internal set
        var status by mutableStateOf(Status.RUNNING)
            internal set

        @Volatile
        internal var cancelled = false

        /** The stream being read: closed on cancel, so a stalled server doesn't keep it going. */
        @Volatile
        internal var body: java.io.InputStream? = null

        /** 0..1, or null when the server didn't say how big it is. */
        val progress: Float? get() = if (total > 0) (received.toFloat() / total).coerceIn(0f, 1f) else null
    }

    private val files = DownloadFiles(context)
    private val io = Executors.newCachedThreadPool()

    /** Reading the folder one at a time, so an older list never lands after a newer one. */
    private val listing = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var nextId = 1L

    /** Running, failed and cancelled downloads of this run, newest first. */
    val active = mutableStateListOf<Item>()

    /** The finished files in the Download folder (earlier runs too), newest first. */
    var saved by mutableStateOf<List<SavedFile>>(emptyList())
        private set

    /** A download began: the app shows the Downloads screen. */
    var onStarted: () -> Unit = {}

    init {
        // Downloads cut short when the app was closed last time. Once per process: a recreated
        // activity builds a new HoltApp while the old one may still be downloading.
        if (cleaned.compareAndSet(false, true)) io.execute { files.cleanUp() }
    }

    /** Reads the Download folder again (the Downloads screen calls it when shown). */
    fun refresh() = reload {}

    /** Reads the folder (after whatever was asked before), then [then] on the main thread. */
    private fun reload(then: () -> Unit) {
        listing.execute {
            val list = runCatching { files.list() }.getOrNull()
            main.post {
                if (list != null) saved = list
                then()
            }
        }
    }

    /** The engine handed over a response it won't show: save it. */
    fun start(response: WebResponse) {
        val body = response.body
        if (body == null || response.statusCode !in 200..299) {
            runCatching { body?.close() }
            toasts.show(R.string.downloads_failed, DownloadNames.fileName(null, response.uri, null) { null })
            return
        }
        val serverType = header(response, "content-type")
        val name = DownloadNames.fileName(header(response, "content-disposition"), response.uri, serverType) {
            MimeTypeMap.getSingleton().getExtensionFromMimeType(it)
        }
        val mime = DownloadNames.mimeType(serverType, name) { MimeTypeMap.getSingleton().getMimeTypeFromExtension(it) }
        val total = header(response, "content-length")?.trim()?.toLongOrNull() ?: -1L
        // Slow servers: don't give up after Gecko's default 30 seconds of silence.
        response.setReadTimeoutMillis(READ_TIMEOUT_MS)

        val item = Item(nextId++, name, mime, total)
        item.body = body
        active.add(0, item)
        onStarted()
        io.execute { save(item, body) }
    }

    /** "Download link" / "Save image": fetched by the engine itself, so the site's cookies go along. */
    fun download(url: String, referrer: String?, incognito: Boolean) {
        val request = WebRequest.Builder(url).apply { if (!referrer.isNullOrBlank()) referrer(referrer) }.build()
        val flags = if (incognito) GeckoWebExecutor.FETCH_FLAGS_PRIVATE else GeckoWebExecutor.FETCH_FLAGS_NONE
        GeckoWebExecutor(runtime).fetch(request, flags).accept(
            { response -> main.post { if (response != null) start(response) } },
            { _ -> main.post { toasts.show(R.string.downloads_failed, DownloadNames.fileName(null, url, null) { null }) } },
        )
    }

    private fun save(item: Item, body: java.io.InputStream) {
        var pending: DownloadFiles.Pending? = null
        var received = 0L
        val file: SavedFile
        try {
            val p = files.create(item.name, item.mime)
            pending = p
            main.post { item.name = p.name }
            var shownAt = 0L
            body.use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    if (item.cancelled) throw InterruptedException()
                    val n = input.read(buf)
                    if (n < 0) break
                    p.out.write(buf, 0, n)
                    received += n
                    val now = SystemClock.uptimeMillis()
                    if (now - shownAt > PROGRESS_EVERY_MS) {
                        shownAt = now
                        val r = received
                        main.post { item.received = r }
                    }
                }
            }
            if (item.cancelled) throw InterruptedException()
            file = files.finish(p, item.mime, received)
        } catch (_: Exception) {
            runCatching { body.close() }
            pending?.let(files::discard)
            main.post {
                if (item.cancelled) {
                    item.status = Status.CANCELLED
                } else {
                    item.status = Status.FAILED
                    toasts.show(R.string.downloads_failed, item.name)
                }
            }
            return
        }
        // The file is complete from here on: nothing below may throw it away.
        // Nothing opens by itself, not even an APK: a site can start a download without being
        // asked, so only OK on the file opens it (the Downloads screen has the focus on it).
        reload {
            if (item.cancelled) {
                // Cancelled at the very last moment: the user said no, so no file.
                item.status = Status.CANCELLED
                delete(file, quiet = true)
                return@reload
            }
            active.remove(item)
            toasts.show(R.string.downloads_done, file.name)
        }
    }

    fun cancel(item: Item) {
        if (item.status == Status.RUNNING) {
            item.cancelled = true
            item.status = Status.CANCELLED
            // Unblocks a read waiting on a silent server (closing on the io side: it may block too).
            item.body?.let { b -> io.execute { runCatching { b.close() } } }
        } else {
            active.remove(item)
        }
    }

    /**
     * OK on a finished file: Android asks which app opens it (an APK: its installer, which asks
     * again). With no app for that type, the TV's own Downloads view (on Android 8 and 9 it
     * doesn't show Holt Web's folder, so that's just the best there is).
     */
    fun open(file: SavedFile) {
        val view = Intent(Intent.ACTION_VIEW)
            .setDataAndType(file.uri, file.mime.ifBlank { "*/*" })
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (view.resolveActivity(context.packageManager) != null) {
            // The chooser passes the read permission on to the app picked.
            val chooser = Intent.createChooser(view, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(chooser) }.isSuccess) return
        }
        val folder = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(folder) }.isSuccess) return
        toasts.show(R.string.downloads_no_app, file.name)
    }

    /** [quiet]: no message (a download cancelled at the last moment). */
    fun delete(file: SavedFile, quiet: Boolean = false) {
        io.execute {
            val ok = files.delete(file)
            reload {
                if (!quiet) toasts.show(if (ok) R.string.downloads_deleted else R.string.downloads_delete_failed, file.name)
            }
        }
    }

    private companion object {
        /** Leftovers were cleaned up in this process. */
        val cleaned = java.util.concurrent.atomic.AtomicBoolean(false)
        const val READ_TIMEOUT_MS = 2 * 60_000L
        const val PROGRESS_EVERY_MS = 250L

        fun header(response: WebResponse, name: String): String? =
            response.headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
    }
}
