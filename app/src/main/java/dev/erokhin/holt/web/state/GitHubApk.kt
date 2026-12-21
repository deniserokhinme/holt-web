package dev.erokhin.holt.web.state

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * APKs from GitHub releases: the latest release of a repository, downloading its APK (with the
 * SHA-256 GitHub gives) and handing it to Android's installer. Used for Holt Web's own updates
 * and for installing Holt Drop.
 *
 * Nothing about the user goes to GitHub: these are ordinary requests for public releases.
 */
object GitHubApk {
    class Release(
        val version: String,
        val notes: String,
        val apkUrl: String,
        val size: Long,
        /** Lowercase hex, when GitHub gives it. */
        val sha256: String?,
    )

    class Cancelled : Exception()

    /** The latest release of "owner/name" with an APK for this device, or null if there's none. */
    fun latest(repo: String): Release? {
        val conn = open("https://api.github.com/repos/$repo/releases/latest").apply {
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        try {
            if (conn.responseCode == HttpURLConnection.HTTP_NOT_FOUND) return null // no releases yet
            if (conn.responseCode != HttpURLConnection.HTTP_OK) error("GitHub: ${conn.responseCode}")
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val assets = json.optJSONArray("assets") ?: return null
            val apks = (0 until assets.length()).map { assets.getJSONObject(it) }
                .filter { it.optString("name").endsWith(".apk") }
            val apk = Updater.pickApk(apks) { it.optString("name") } ?: return null
            return Release(
                version = json.optString("tag_name").removePrefix("v"),
                notes = Updater.cleanNotes(json.optString("body")),
                apkUrl = apk.optString("browser_download_url"),
                size = apk.optLong("size"),
                sha256 = apk.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")?.lowercase(),
            )
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Downloads the release's APK into [file] and checks its SHA-256. [progress] gets whole
     * percents; [cancelled] is asked between chunks. The messages are the user's language.
     */
    fun download(
        r: Release,
        file: File,
        failed: String,
        damaged: String,
        cancelled: () -> Boolean = { false },
        progress: (Int) -> Unit = {},
    ): File {
        file.parentFile?.mkdirs()
        val digest = MessageDigest.getInstance("SHA-256")
        val conn = open(r.apkUrl)
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) error("$failed (${conn.responseCode})")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: r.size
            var read = 0L
            var shown = -1
            conn.inputStream.use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (cancelled()) throw Cancelled()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        digest.update(buf, 0, n)
                        read += n
                        val percent = if (total > 0) (read * 100 / total).toInt() else 0
                        if (percent != shown) {
                            shown = percent
                            progress(percent)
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
            error(damaged)
        }
        return file
    }

    /**
     * Hands the APK to Android's installer for [packageName]. The result comes as a broadcast
     * with [action] (to this app only). [quiet]: ask Android 12+ not to confirm (only works for
     * updates of an app this one installed, i.e. Holt Web itself).
     */
    fun install(context: Context, file: File, packageName: String, action: String, quiet: Boolean) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(packageName)
            setSize(file.length())
            if (quiet && Build.VERSION.SDK_INT >= 31) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                session.openWrite("${packageName}.apk", 0, file.length()).use { out ->
                    file.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                val intent = Intent(action).setPackage(context.packageName)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                session.commit(PendingIntent.getBroadcast(context, id, intent, flags).intentSender)
            }
        } catch (e: Exception) {
            // Not committed: drop it, or the system keeps it (an app may have only so many).
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            // GitHub wants a User-Agent; this one says nothing about the user.
            setRequestProperty("User-Agent", "HoltWeb")
        }
}
