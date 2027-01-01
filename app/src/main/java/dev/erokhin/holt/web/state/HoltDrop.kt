package dev.erokhin.holt.web.state

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import dev.erokhin.holt.web.R
import java.io.File
import java.util.concurrent.Executors

/**
 * Holt Drop, the companion app that receives from phones and computers (Quick Share, LocalSend)
 * and hands links and photos to Holt Web. Holt Web can install it straight from its GitHub
 * releases, update it, and open it. Android asks the user to confirm the install.
 */
class HoltDrop(
    private val context: Context,
    private val toasts: Toaster,
) {
    sealed interface State {
        data object Idle : State
        data object Checking : State
        data class Downloading(val progress: Float) : State
        data object Installing : State
        data class Failed(val message: String) : State
    }

    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    /** The installed version, or null when Holt Drop isn't on this TV. */
    var installed by mutableStateOf(installedVersion())
        private set

    /** The latest release on GitHub, once asked for. */
    var latest by mutableStateOf<Release?>(null)
        private set

    var state by mutableStateOf<State>(State.Idle)
        private set

    /** Installed, and GitHub has a newer version. */
    val updatable: Boolean
        get() {
            val have = installed ?: return false
            val next = latest ?: return false
            return Updater.isNewer(next.version, have)
        }

    val busy: Boolean
        get() = state is State.Checking || state is State.Downloading || state is State.Installing

    private var lastCheck = 0L

    /** The resources in the current language (messages are made on the download thread too). */
    private val res get() = toasts.res()

    private val installResult = InstallResult()

    /** Installed, updated or removed some other way (adb, the Play Store, the TV's settings). */
    private val packageChanges = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            if (intent.data?.schemeSpecificPart == PACKAGE) refresh()
        }
    }

    init {
        ContextCompat.registerReceiver(
            context,
            installResult,
            IntentFilter(ACTION_INSTALL_STATUS),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        ContextCompat.registerReceiver(
            context,
            packageChanges,
            IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addDataScheme("package")
            },
            ContextCompat.RECEIVER_EXPORTED,
        )
    }

    /** The activity goes away: its receivers go with it. */
    fun unregister() {
        runCatching { context.unregisterReceiver(installResult) }
        runCatching { context.unregisterReceiver(packageChanges) }
    }

    private val dir get() = File(context.cacheDir, "holt-drop")

    /** Is it installed, and which version (the settings and the intro call this when shown). */
    fun refresh() {
        installed = installedVersion()
    }

    /**
     * Holt Web installs and updates it itself (the GitHub build); the Play build only links to its
     * releases page ([RELEASES]): Play doesn't allow installing other apps that way.
     */
    val canInstall: Boolean get() = !dev.erokhin.holt.web.BuildConfig.PLAY_STORE_BUILD

    /** Asks GitHub for the latest release, at most every 10 minutes, quietly. */
    fun checkLatest() {
        refresh()
        if (!canInstall || busy || System.currentTimeMillis() - lastCheck < 10 * 60_000L) return
        lastCheck = System.currentTimeMillis()
        io.execute {
            val r = runCatching { GitHubApk.latest(REPO) }.getOrNull()
            main.post { if (r != null) latest = r }
        }
    }

    /** Downloads the latest release and hands it to Android's installer (install or update). */
    fun install() {
        if (!canInstall || busy) return
        state = State.Checking
        io.execute {
            val result = runCatching {
                val r = GitHubApk.latest(REPO) ?: error(res.getString(R.string.holt_drop_no_release))
                main.post {
                    latest = r
                    state = State.Downloading(0f)
                }
                dir.listFiles()?.forEach { it.delete() }
                val file = GitHubApk.download(
                    r, File(dir, "holt-drop-${r.version}.apk"),
                    res.getString(R.string.updates_download_failed), res.getString(R.string.updates_damaged),
                    progress = { percent -> main.post { if (state is State.Downloading) state = State.Downloading(percent / 100f) } },
                )
                main.post { state = State.Installing }
                GitHubApk.install(context, file, PACKAGE, ACTION_INSTALL_STATUS, quiet = false)
            }
            result.onFailure { e ->
                main.post { state = State.Failed(e.message ?: res.getString(R.string.updates_download_failed)) }
            }
        }
    }

    /** Opens Holt Drop (its TV launcher entry, or the ordinary one). */
    fun open() {
        val pm = context.packageManager
        val intent = pm.getLeanbackLaunchIntentForPackage(PACKAGE) ?: pm.getLaunchIntentForPackage(PACKAGE) ?: return
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    private fun installedVersion(): String? =
        runCatching { context.packageManager.getPackageInfo(PACKAGE, 0).versionName ?: "" }.getOrNull()

    /** What Android's installer says: needs a confirmation, done, failed, or was cancelled. */
    private inner class InstallResult : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                    if (confirm != null) runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
                PackageInstaller.STATUS_SUCCESS -> {
                    state = State.Idle
                    refresh()
                    dir.listFiles()?.forEach { it.delete() }
                    toasts.show(R.string.holt_drop_done)
                }
                PackageInstaller.STATUS_FAILURE_ABORTED -> {
                    state = State.Idle
                    toasts.show(R.string.updates_cancelled)
                }
                else -> {
                    val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                    state = State.Failed(
                        if (message.isNullOrBlank()) res.getString(R.string.updates_install_failed)
                        else res.getString(R.string.updates_install_failed_why, message),
                    )
                }
            }
        }
    }

    companion object {
        const val PACKAGE = "dev.erokhin.holt.drop"
        const val REPO = "deniserokhinme/holt-drop"
        const val PAGE = "https://github.com/$REPO"
        const val RELEASES = "$PAGE/releases/latest"
        private const val ACTION_INSTALL_STATUS = "dev.erokhin.holt.web.DROP_INSTALL_STATUS"
    }
}
