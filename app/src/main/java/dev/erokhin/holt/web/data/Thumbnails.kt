package dev.erokhin.holt.web.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Executors

/**
 * Small screenshots of liked pages, kept on disk (files/thumbs) so the home screen can show
 * what a site looks like. Reads observe [version], so cards redraw when a new picture arrives.
 * Pictures are read from disk in the background: the first [get] answers null, a later one (after
 * [version] changed) the picture. Used on the main thread.
 */
class Thumbnails(filesDir: File) {
    private val dir = File(filesDir, "thumbs").apply { mkdirs() }
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    /** A page's picture, or none ([image] null: there's no file). */
    private class Entry(val image: ImageBitmap?, val bytes: Int)

    /** The pictures in memory, up to [CACHE_BYTES]; the least recently shown go first. */
    private val cache = object : LruCache<String, Entry>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: Entry) = value.bytes.coerceAtLeast(1)
    }

    /** Being read from disk. A [save] or [delete] meanwhile drops the read's answer (it'd be older). */
    private val loading = HashSet<String>()

    var version by mutableIntStateOf(0)
        private set

    fun get(url: String): ImageBitmap? {
        version
        cache.get(url)?.let { return it.image }
        if (loading.add(url)) {
            val file = fileFor(url)
            io.execute {
                val bitmap = if (file.exists()) runCatching {
                    // No transparency in a screenshot: half the memory.
                    BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 })
                }.getOrNull() else null
                main.post {
                    if (!loading.remove(url)) return@post
                    cache.put(url, Entry(bitmap?.asImageBitmap(), bitmap?.byteCount ?: 0))
                    if (bitmap != null) version++
                }
            }
        }
        return null
    }

    fun save(url: String, bitmap: Bitmap) {
        loading.remove(url)
        cache.put(url, Entry(bitmap.asImageBitmap(), bitmap.byteCount))
        version++
        val file = fileFor(url)
        io.execute {
            // The page is opened again and again: a fresh enough file stays as it is.
            if (file.exists() && System.currentTimeMillis() - file.lastModified() < REWRITE_AFTER_MS) return@execute
            runCatching { file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 80, it) } }
        }
    }

    fun delete(url: String) {
        loading.remove(url)
        cache.remove(url)
        version++
        val file = fileFor(url)
        io.execute { file.delete() }
    }

    /** Deletes the pictures of pages no longer liked ([liked]: the liked addresses). */
    fun keepOnly(liked: Collection<String>) {
        val keep = liked.mapTo(HashSet()) { fileFor(it).name }
        io.execute {
            dir.listFiles()?.forEach { if (it.name !in keep) it.delete() }
        }
    }

    private fun fileFor(url: String): File {
        val hash = MessageDigest.getInstance("SHA-1").digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return File(dir, "$hash.jpg")
    }

    private companion object {
        const val CACHE_BYTES = 16 * 1024 * 1024
        const val REWRITE_AFTER_MS = 10 * 60_000L
    }
}
