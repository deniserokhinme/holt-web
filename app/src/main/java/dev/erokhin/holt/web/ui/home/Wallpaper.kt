package dev.erokhin.holt.web.ui.home

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import dev.erokhin.holt.web.HoltApp
import dev.erokhin.holt.web.R
import dev.erokhin.holt.web.ui.theme.*
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

object Wallpapers {
    /**
     * Each id with its name (a string resource). Not "url": an image from a site is set from the
     * page's own menu (right click → use as home background), not by typing its address.
     */
    fun options(): List<Pair<String, Int>> = listOf(
        "none" to R.string.settings_appearance_wallpaper_none,
        "aurora" to R.string.settings_appearance_wallpaper_aurora,
        "sunset" to R.string.settings_appearance_wallpaper_sunset,
        "ocean" to R.string.settings_appearance_wallpaper_ocean,
        "bing" to R.string.settings_appearance_wallpaper_bing,
        "gallery" to R.string.settings_appearance_wallpaper_gallery,
    )

    /** Downloaded images, kept for the life of the app. */
    val cache = HashMap<String, ImageBitmap>()
}

/** Background of the home screen: theme color, a soft gradient, or a photo with a dark veil. */
@Composable
fun HomeBackground(app: HoltApp) {
    when (app.settings.wallpaper) {
        "aurora" -> GradientBackground(listOf("mauve" to Offset(0.15f, 0.1f), "blue" to Offset(0.85f, 0.35f), "teal" to Offset(0.4f, 1.0f)))
        "sunset" -> GradientBackground(listOf("peach" to Offset(0.1f, 0.95f), "red" to Offset(0.55f, 1.1f), "mauve" to Offset(0.95f, 0.1f)))
        "ocean" -> GradientBackground(listOf("sapphire" to Offset(0.1f, 0.15f), "blue" to Offset(0.9f, 0.9f), "teal" to Offset(0.5f, 0.5f)))
        "bing" -> PhotoBackground("bing:" + SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date())) { bingImageUrl() }
        "url" -> if (app.settings.wallpaperUrl.isNotBlank()) PhotoBackground("url:" + app.settings.wallpaperUrl) { app.settings.wallpaperUrl }
            else Box(Modifier.fillMaxSize().background(C.Bg))
        "file" -> if (app.settings.wallpaperFile.isNotBlank()) PhotoBackground("file:${app.settings.wallpaperFile}:${app.settings.wallpaperVersion}") { app.settings.wallpaperFile }
            else Box(Modifier.fillMaxSize().background(C.Bg))
        else -> Box(Modifier.fillMaxSize().background(C.Bg))
    }
}

@Composable
private fun GradientBackground(blobs: List<Pair<String, Offset>>) {
    val base = C.Bg
    val alpha = if (C.flavor.isLight) 0.30f else 0.22f
    val colors = blobs.map { (name, pos) -> C.flavor.accents.getValue(name) to pos }
    Canvas(Modifier.fillMaxSize()) {
        drawRect(base)
        val radius = max(size.width, size.height) * 0.6f
        colors.forEach { (color, pos) ->
            val center = Offset(size.width * pos.x, size.height * pos.y)
            drawCircle(
                brush = Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), center, radius),
                radius = radius,
                center = center,
            )
        }
    }
}

@Composable
private fun PhotoBackground(key: String, resolveUrl: suspend () -> String?) {
    val image by produceState(Wallpapers.cache[key], key) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                runCatching { resolveUrl()?.let { load(it) } }.getOrNull()
            }?.also { Wallpapers.cache[key] = it }
        }
    }
    Box(Modifier.fillMaxSize().background(C.Bg)) {
        val img = image
        if (img != null) {
            Image(img, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            // Veil so text and tiles stay readable on any photo.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(C.Bg.copy(alpha = 0.55f), C.Bg.copy(alpha = 0.88f))),
                ),
            )
        }
    }
}

private fun fetch(url: String): ByteArray {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = 10_000
    conn.readTimeout = 15_000
    conn.setRequestProperty("User-Agent", "HoltWeb/0.3")
    try {
        return conn.inputStream.use { it.readBytes() }
    } finally {
        conn.disconnect()
    }
}

/** Loads a picture from a web address or a file path, scaled down to about screen size. */
private fun load(source: String): ImageBitmap? {
    val bytes = if (source.startsWith("/")) java.io.File(source).readBytes() else fetch(source)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= 1920) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
}

private fun bingImageUrl(): String? {
    val json = String(fetch("https://www.bing.com/HPImageArchive.aspx?format=js&idx=0&n=1&mkt=en-US"))
    val path = JSONObject(json).getJSONArray("images").getJSONObject(0).getString("url")
    return if (path.startsWith("http")) path else "https://www.bing.com$path"
}
