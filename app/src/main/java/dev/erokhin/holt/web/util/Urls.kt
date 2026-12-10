package dev.erokhin.holt.web.util

import android.net.Uri

/** The host part of an address ("www.example.com"), or the text itself if it has none. */
fun hostOf(url: String): String = try {
    Uri.parse(url).host ?: url
} catch (_: Exception) {
    url
}
