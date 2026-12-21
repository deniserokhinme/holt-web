package dev.erokhin.holt.web.state

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.MimeTypeMap
import dev.erokhin.holt.web.R
import java.io.File
import java.util.concurrent.Executors

/**
 * Pictures that other apps open with us (e.g. photos sent with Holt Drop). They arrive as
 * content:// addresses only this app may read, so each is copied into the cache and opened in a
 * tab: the engine shows it like any image page (hold OK on it → "Use as home background").
 */
class SharedPictures(
    private val context: Context,
    private val browser: BrowserController,
    private val toasts: Toaster,
) {
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val dir get() = File(context.cacheDir, "pictures")

    fun open(uri: Uri, type: String?) {
        val ext = MimeTypeMap.getSingleton()
            .getExtensionFromMimeType(type ?: context.contentResolver.getType(uri)) ?: "jpg"
        io.execute {
            val file = runCatching { copy(uri, ext) }.getOrNull()
            main.post {
                if (file != null) browser.open(Uri.fromFile(file).toString())
                else toasts.show(R.string.settings_appearance_picture_unreadable)
            }
        }
    }

    private fun copy(uri: Uri, ext: String): File? {
        val dir = dir.apply { mkdirs() }
        // Keep only the last few.
        dir.listFiles()?.sortedBy { it.lastModified() }?.dropLast(KEEP)?.forEach { it.delete() }
        val file = File(dir, "picture-${System.currentTimeMillis()}.$ext")
        val copied = context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        return file.takeIf { copied != null }
    }

    private companion object {
        const val KEEP = 20
    }
}
