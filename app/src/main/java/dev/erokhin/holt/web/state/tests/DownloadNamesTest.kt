package dev.erokhin.holt.web.state.tests

import dev.erokhin.holt.web.state.DownloadNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadNamesTest {
    private val ext = mapOf("application/pdf" to "pdf", "image/png" to "png", "application/zip" to "zip")
    private val types = ext.entries.associate { (k, v) -> v to k }

    private fun name(disposition: String?, url: String, mime: String? = null) =
        DownloadNames.fileName(disposition, url, mime) { ext[it] }

    @Test
    fun nameFromDisposition() {
        assertEquals("report.pdf", name("attachment; filename=\"report.pdf\"", "https://x.com/get?id=1"))
        assertEquals("report.pdf", name("attachment; filename=report.pdf", "https://x.com/get"))
        assertEquals("naïve файл.txt", name("attachment; filename=\"x.txt\"; filename*=UTF-8''na%C3%AFve%20%D1%84%D0%B0%D0%B9%D0%BB.txt", "https://x.com/"))
    }

    @Test
    fun nameFromUrl() {
        assertEquals("app-release.apk", name(null, "https://github.com/a/b/releases/download/v1/app-release.apk"))
        assertEquals("my file.zip", name(null, "https://x.com/files/my%20file.zip?token=abc#top"))
        assertEquals("c++.txt", name(null, "https://x.com/c++.txt"))
    }

    @Test
    fun extensionFromType() {
        assertEquals("get.pdf", name(null, "https://x.com/get?id=1", "application/pdf; charset=binary"))
        assertEquals("download.png", name(null, "https://x.com/", "image/png"))
        assertEquals("download", name(null, "blob:https://x.com/123", "application/octet-stream"))
        // An extension is kept as it is.
        assertEquals("archive.tar.gz", name(null, "https://x.com/archive.tar.gz", "application/zip"))
    }

    @Test
    fun unsafeNames() {
        assertEquals("passwd", name("attachment; filename=\"../../etc/passwd\"", "https://x.com/"))
        assertEquals("a_b_c.txt", name("attachment; filename=\"a:b*c.txt\"", "https://x.com/"))
        assertEquals("hidden.txt", name("attachment; filename=\".hidden.txt\"", "https://x.com/"))
        val long = name("attachment; filename=\"${"a".repeat(300)}.apk\"", "https://x.com/")
        assertEquals(200, long.length)
        assertTrue(long.endsWith(".apk"))
        // Limited in bytes: Cyrillic letters take two each, an emoji four (and isn't cut in half).
        val cyrillic = name("attachment; filename*=UTF-8''${"%D1%84".repeat(150)}.zip", "https://x.com/")
        assertTrue(cyrillic.toByteArray().size <= 200)
        assertTrue(cyrillic.endsWith("ф.zip"))
        val emoji = name("attachment; filename=\"${"😀".repeat(60)}.txt\"", "https://x.com/")
        assertTrue(emoji.toByteArray().size <= 200)
        assertEquals("😀".repeat(49) + ".txt", emoji)
    }

    @Test
    fun mimeTypes() {
        val type = { s: String?, n: String -> DownloadNames.mimeType(s, n) { types[it] } }
        assertEquals(DownloadNames.APK_TYPE, type("application/octet-stream", "app.apk"))
        assertEquals(DownloadNames.APK_TYPE, type("application/zip", "App.APK"))
        assertEquals("application/pdf", type("application/octet-stream", "doc.pdf"))
        assertEquals("application/pdf", type("application/force-download", "doc.pdf"))
        assertEquals("image/png", type("image/png; q=1", "x"))
        assertEquals("application/octet-stream", type(null, "noext"))
    }

    @Test
    fun apkAndNumbering() {
        assertTrue(DownloadNames.isApk("x.bin", DownloadNames.APK_TYPE))
        assertTrue(DownloadNames.isApk("Holt.APK", null))
        assertFalse(DownloadNames.isApk("x.zip", "application/zip"))
        assertEquals("app (1).apk", DownloadNames.numbered("app.apk", 1))
        assertEquals("README (2)", DownloadNames.numbered("README", 2))
    }
}
