package dev.erokhin.holt.web.state

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import dev.erokhin.holt.web.data.Prefs
import dev.erokhin.holt.web.i18n.with
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors

/**
 * Updates from the GitHub releases of Holt Web. Asks for the latest release (by hand, or once a
 * day when that's on), downloads the APK for this TV's processor, checks its SHA-256 and hands it
 * to Android's installer. Android only accepts it if it's signed with the same key as the
 * installed app, so the data stays and nobody else's APK can slip in.
 *
 * Nothing about the user goes to GitHub: it's an ordinary request for the latest release.
 */
class Updater(
    private val context: Context,
    private val prefs: Prefs,
    private val toasts: Toaster,
) {
    class Release(
        val version: String,
        val notes: String,
        val apkUrl: String,
        val size: Long,
        /** Lowercase hex, when GitHub gives it. */
        val sha256: String?,
    )

    sealed interface State {
        data object Idle : State
        data object Checking : State
        data object UpToDate : State
        data class Available(val release: Release) : State
        data class Downloading(val release: Release, val progress: Float) : State
        data class Installing(val release: Release) : State
        data class Failed(val message: String, val release: Release?) : State
    }

    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    /** The installed version, e.g. "1.0.0". */
    val current: String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull().orEmpty()

    var state by mutableStateOf<State>(State.Idle)
        private set

    /** The window with the new version, its notes and the Update button. */
    var dialog by mutableStateOf(false)
        private set

    var autoCheck by mutableStateOf(prefs.autoUpdate)
        private set

    private var dismissed by mutableStateOf(prefs.dismissedUpdate)

    /** The newer version the home screen offers (until "Later"). */
    val offered: Release?
        get() = (state as? State.Available)?.release?.takeIf { it.version != dismissed }

    /** The release the window is about (whatever is happening to it). */
    val release: Release?
        get() = when (val s = state) {
            is State.Available -> s.release
            is State.Downloading -> s.release
            is State.Installing -> s.release
            is State.Failed -> s.release
            else -> null
        }

    @Volatile private var cancelled = false

    /** The downloaded and checked APK, so a second "Update" doesn't download it again. */
    private var ready: Pair<String, File>? = null

    init {
        ContextCompat.registerReceiver(
            context,
            InstallResult(),
            IntentFilter(ACTION_INSTALL_STATUS),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        // Leftovers from an update that has already happened.
        io.execute { dir.listFiles()?.forEach { it.delete() } }
    }

    private val dir get() = File(context.cacheDir, "update")

    /** The texts in the current language (messages are made on the download thread too). */
    private val s get() = toasts.texts().updates

    fun changeAutoCheck(on: Boolean) {
        prefs.autoUpdate = on
        autoCheck = on
        if (on) checkIfDue()
    }

    /** On start: at most once a day, and only when automatic checks are on. */
    fun checkIfDue() {
        if (autoCheck && System.currentTimeMillis() - prefs.lastUpdateCheck > DAY) check(manual = false)
    }

    /** Settings → About → Check for updates (manual) or the daily check (quiet unless there's news). */
    fun check(manual: Boolean) {
        if (state is State.Checking || state is State.Downloading || state is State.Installing) return
        state = State.Checking
        io.execute {
            val result = runCatching { latest() }
            main.post {
                result.onSuccess { latest ->
                    prefs.lastUpdateCheck = System.currentTimeMillis()
                    if (latest != null && isNewer(latest.version, current)) {
                        state = State.Available(latest)
                        if (manual) dialog = true
                    } else {
                        state = State.UpToDate
                        if (manual) toasts.show { updates.latest.with("version" to current) }
                    }
                }.onFailure {
                    state = if (manual) State.Failed(s.noConnection, null) else State.Idle
                }
            }
        }
    }

    fun openDialog() {
        dialog = true
    }

    /** "Later" or Back: the home screen stops offering this version (About still has it). */
    fun closeDialog() {
        dialog = false
        val r = release ?: return
        if (state is State.Available || state is State.Failed) {
            prefs.dismissedUpdate = r.version
            dismissed = r.version
        }
    }

    fun cancel() {
        cancelled = true
    }

    /** Downloads the APK (or reuses the one already checked) and installs it. */
    fun update() {
        val r = release ?: return
        if (state is State.Downloading || state is State.Installing) return
        val done = ready?.takeIf { it.first == r.version && it.second.exists() }?.second
        if (done != null) {
            install(r, done)
            return
        }
        cancelled = false
        state = State.Downloading(r, 0f)
        io.execute {
            val result = runCatching { download(r) }
            main.post {
                result.onSuccess { file ->
                    ready = r.version to file
                    install(r, file)
                }.onFailure { e ->
                    state = if (e is Cancelled) State.Available(r) else State.Failed(e.message ?: s.downloadFailed, r)
                }
            }
        }
    }

    // --- GitHub ---

    private fun latest(): Release? {
        val conn = open(API_URL).apply { setRequestProperty("Accept", "application/vnd.github+json") }
        try {
            if (conn.responseCode == HttpURLConnection.HTTP_NOT_FOUND) return null // no releases yet
            if (conn.responseCode != HttpURLConnection.HTTP_OK) error("GitHub: ${conn.responseCode}")
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val assets = json.optJSONArray("assets") ?: return null
            val apks = (0 until assets.length()).map { assets.getJSONObject(it) }
                .filter { it.optString("name").endsWith(".apk") }
            val apk = pickApk(apks) { it.optString("name") } ?: return null
            return Release(
                version = json.optString("tag_name").removePrefix("v"),
                notes = cleanNotes(json.optString("body")),
                apkUrl = apk.optString("browser_download_url"),
                size = apk.optLong("size"),
                sha256 = apk.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")?.lowercase(),
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun download(r: Release): File {
        val dir = dir.apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "holt-web-${r.version}.apk")
        val digest = MessageDigest.getInstance("SHA-256")
        val conn = open(r.apkUrl)
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) error("${s.downloadFailed} (${conn.responseCode})")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: r.size
            var read = 0L
            var shown = -1
            conn.inputStream.use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (cancelled) throw Cancelled()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        digest.update(buf, 0, n)
                        read += n
                        val percent = if (total > 0) (read * 100 / total).toInt() else 0
                        if (percent != shown) {
                            shown = percent
                            main.post { if (state is State.Downloading) state = State.Downloading(r, percent / 100f) }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            file.delete()
            throw e
        } finally {
            conn.disconnect()
        }
        val hex = digest.digest().joinToString("") { "%02x".format(it) }
        if (r.sha256 != null && hex != r.sha256) {
            file.delete()
            error(s.damaged)
        }
        return file
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            // GitHub wants a User-Agent; this one says nothing about the user.
            setRequestProperty("User-Agent", "HoltWeb")
        }

    // --- Installing ---

    private fun install(r: Release, file: File) {
        state = State.Installing(r)
        io.execute {
            val result = runCatching {
                val installer = context.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                    setAppPackageName(context.packageName)
                    setSize(file.length())
                    // Once Holt Web installed itself, Android 12+ lets later updates go without asking.
                    if (Build.VERSION.SDK_INT >= 31) {
                        setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                    }
                }
                val id = installer.createSession(params)
                installer.openSession(id).use { session ->
                    session.openWrite("holt-web.apk", 0, file.length()).use { out ->
                        file.inputStream().use { it.copyTo(out) }
                        session.fsync(out)
                    }
                    val intent = Intent(ACTION_INSTALL_STATUS).setPackage(context.packageName)
                    val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                        (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                    session.commit(PendingIntent.getBroadcast(context, id, intent, flags).intentSender)
                }
            }
            result.onFailure { e ->
                main.post { state = State.Failed(e.message ?: s.installNotStarted, r) }
            }
        }
    }

    /** What Android's installer says: needs a confirmation, failed, or was cancelled. */
    private inner class InstallResult : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            val r = release
            when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                    if (confirm != null) runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
                // The new version replaces this process; nothing more to do.
                PackageInstaller.STATUS_SUCCESS -> Unit
                PackageInstaller.STATUS_FAILURE_ABORTED -> {
                    if (r != null) state = State.Available(r)
                    toasts.show { updates.cancelled }
                }
                else -> {
                    val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                    state = State.Failed(
                        if (message.isNullOrBlank()) s.installFailed else s.installFailedWhy.with("reason" to message),
                        r,
                    )
                }
            }
        }
    }

    private class Cancelled : Exception()

    companion object {
        private const val API_URL = "https://api.github.com/repos/deniserokhinme/holt-web/releases/latest"
        private const val ACTION_INSTALL_STATUS = "dev.erokhin.holt.web.INSTALL_STATUS"
        private const val DAY = 24 * 60 * 60 * 1000L
        private val ABIS = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")

        /**
         * The APK for this device: the one for its processor (holt-web-1.1.0-arm64-v8a.apk),
         * otherwise one built for every processor (holt-web-1.0.0.apk).
         */
        fun <T> pickApk(apks: List<T>, abis: List<String> = Build.SUPPORTED_ABIS.toList(), name: (T) -> String): T? =
            abis.firstNotNullOfOrNull { abi -> apks.firstOrNull { name(it).endsWith("-$abi.apk") } }
                ?: apks.firstOrNull { apk -> ABIS.none { name(apk).endsWith("-$it.apk") } }

        /** 1.10.0 is newer than 1.9.2; "v" and anything after "-" don't count. */
        fun isNewer(candidate: String, installed: String): Boolean {
            fun parts(v: String) = v.removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
            val a = parts(candidate)
            val b = parts(installed)
            for (i in 0 until maxOf(a.size, b.size)) {
                val x = a.getOrElse(i) { 0 }
                val y = b.getOrElse(i) { 0 }
                if (x != y) return x > y
            }
            return false
        }

        /** GitHub's release notes without the Markdown and the "Full Changelog" link. */
        internal fun cleanNotes(body: String): String =
            body.lines()
                .map { it.trim() }
                .filterNot { it.startsWith("**Full Changelog**") || it.startsWith("<!--") }
                .map { line ->
                    line.removePrefix("### ").removePrefix("## ").removePrefix("# ")
                        .replace(Regex("^[*-] "), "• ")
                        .replace("**", "")
                }
                .joinToString("\n")
                .replace(Regex("\n{3,}"), "\n\n")
                .trim()
    }
}
