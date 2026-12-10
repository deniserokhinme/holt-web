package dev.erokhin.holt.web.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
 */
class Thumbnails(filesDir: File) {
    private val dir = File(filesDir, "thumbs").apply { mkdirs() }
    private val cache = HashMap<String, ImageBitmap?>()
    private val io = Executors.newSingleThreadExecutor()

    var version by mutableIntStateOf(0)
        private set

    fun get(url: String): ImageBitmap? {
        version
        return cache.getOrPut(url) {
            val file = fileFor(url)
            if (file.exists()) runCatching { BitmapFactory.decodeFile(file.path)?.asImageBitmap() }.getOrNull() else null
        }
    }

    fun save(url: String, bitmap: Bitmap) {
        cache[url] = bitmap.asImageBitmap()
        version++
        val file = fileFor(url)
        io.execute {
            runCatching { file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 80, it) } }
        }
    }

    fun delete(url: String) {
        cache.remove(url)
        version++
        val file = fileFor(url)
        io.execute { file.delete() }
    }

    private fun fileFor(url: String): File {
        val hash = MessageDigest.getInstance("SHA-1").digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return File(dir, "$hash.jpg")
    }
}
