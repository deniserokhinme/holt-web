package dev.erokhin.holt.web.state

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
import dev.erokhin.holt.web.R
import java.io.File
import java.util.concurrent.Executors

/** A release on GitHub: of Holt Web here, of Holt Drop in [HoltDrop]. */
typealias Release = GitHubApk.Release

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
    private var dialogState by mutableStateOf(false)

    var dialog: Boolean
        get() = dialogState
        private set(value) {
            dialogState = value
            onDialog(value)
        }

    /** The window came up (true) or went (false). */
    var onDialog: (Boolean) -> Unit = {}

    var autoCheck by mutableStateOf(prefs.autoUpdate)
        private set

    /** The GitHub build updates itself; the Play build is updated by Google Play (no checks, no window). */
    val enabled: Boolean get() = !dev.erokhin.holt.web.BuildConfig.PLAY_STORE_BUILD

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

    private val installResult = InstallResult()

    init {
        ContextCompat.registerReceiver(
            context,
            installResult,
            IntentFilter(ACTION_INSTALL_STATUS),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        // Leftovers from an update that has already happened.
        io.execute { dir.listFiles()?.forEach { it.delete() } }
    }

    /** The activity goes away: its receiver goes with it. */
    fun unregister() {
        runCatching { context.unregisterReceiver(installResult) }
    }

    private val dir get() = File(context.cacheDir, "update")

    /** The resources in the current language (messages are made on the download thread too). */
    private val res get() = toasts.res()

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
        if (!enabled) return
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
                        if (manual) toasts.show(R.string.updates_latest, current)
                    }
                }.onFailure {
                    state = if (manual) State.Failed(res.getString(R.string.updates_no_connection), null) else State.Idle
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
            val result = runCatching {
                dir.listFiles()?.forEach { it.delete() }
                GitHubApk.download(
                    r, File(dir, "holt-web-${r.version}.apk"),
                    res.getString(R.string.updates_download_failed), res.getString(R.string.updates_damaged),
                    cancelled = { cancelled },
                    progress = { percent -> main.post { if (state is State.Downloading) state = State.Downloading(r, percent / 100f) } },
                )
            }
            main.post {
                result.onSuccess { file ->
                    ready = r.version to file
                    install(r, file)
                }.onFailure { e ->
                    state = if (e is GitHubApk.Cancelled) State.Available(r) else State.Failed(e.message ?: res.getString(R.string.updates_download_failed), r)
                }
            }
        }
    }

    private fun latest(): Release? = GitHubApk.latest(REPO)

    private fun install(r: Release, file: File) {
        state = State.Installing(r)
        io.execute {
            // Once Holt Web installed itself, Android 12+ lets later updates go without asking.
            val result = runCatching { GitHubApk.install(context, file, context.packageName, ACTION_INSTALL_STATUS, quiet = true) }
            result.onFailure { e ->
                main.post { state = State.Failed(e.message ?: res.getString(R.string.updates_install_not_started), r) }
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
                    toasts.show(R.string.updates_cancelled)
                }
                else -> {
                    val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                    state = State.Failed(
                        if (message.isNullOrBlank()) res.getString(R.string.updates_install_failed)
                        else res.getString(R.string.updates_install_failed_why, message),
                        r,
                    )
                }
            }
        }
    }

    companion object {
        private const val REPO = "deniserokhinme/holt-web"
        private const val ACTION_INSTALL_STATUS = "dev.erokhin.holt.web.INSTALL_STATUS"
        private const val DAY = 24 * 60 * 60 * 1000L
        private val ABIS = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")

        /**
         * The APK for this device: the one for its processor (holt-web-1.1.0-arm64-v8a.apk),
         * otherwise one built for every processor (holt-web-1.0.0.apk). Never [TV_APK]: that's the
         * armeabi-v7a one again, under a name that stays the same for installing with a code.
         */
        fun <T> pickApk(apks: List<T>, abis: List<String> = Build.SUPPORTED_ABIS.toList(), name: (T) -> String): T? =
            abis.firstNotNullOfOrNull { abi -> apks.firstOrNull { name(it).endsWith("-$abi.apk") } }
                ?: apks.firstOrNull { apk -> name(apk) != TV_APK && ABIS.none { name(apk).endsWith("-$it.apk") } }

        /** The APK at the same address in every release (releases/latest/download/…), for Downloader on a TV. */
        const val TV_APK = "holt-web-tv.apk"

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

        /** Where the release notes' SHA-256 block starts (build.yml writes it); the TV doesn't show it. */
        internal const val CHECKSUMS_MARK = "<!-- checksums -->"

        /** GitHub's release notes without the Markdown, the "Full Changelog" link and the checksums. */
        internal fun cleanNotes(body: String): String =
            body.lines()
                .map { it.trim() }
                .takeWhile { it != CHECKSUMS_MARK }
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
