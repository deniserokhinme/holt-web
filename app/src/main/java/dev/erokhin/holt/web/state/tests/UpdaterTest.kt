package dev.erokhin.holt.web.state.tests

import dev.erokhin.holt.web.state.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    @Test
    fun newerVersions() {
        assertTrue(Updater.isNewer("2026.2.0", "2026.1.0"))
        assertTrue(Updater.isNewer("2026.1.1", "2026.1.0"))
        assertTrue(Updater.isNewer("2027.1.0", "2026.9.9"))
        assertTrue(Updater.isNewer("2026.1.0", "1.1.0"))
        assertTrue(Updater.isNewer("1.10.0", "1.9.2"))
    }

    @Test
    fun sameOrOlderVersions() {
        assertFalse(Updater.isNewer("2026.1.0", "2026.1.0"))
        assertFalse(Updater.isNewer("2026.1.0", "2026.2.0"))
        assertFalse(Updater.isNewer("1.2", "1.2.0"))
    }

    @Test
    fun tagPrefixAndSuffixDoNotCount() {
        assertTrue(Updater.isNewer("v2026.2.0", "2026.1.0"))
        assertFalse(Updater.isNewer("v2026.1.0-beta", "2026.1.0"))
    }

    private val apks = listOf("holt-web-2026.2.0-armeabi-v7a.apk", "holt-web-2026.2.0-arm64-v8a.apk")

    @Test
    fun picksTheApkForTheProcessor() {
        assertEquals("holt-web-2026.2.0-arm64-v8a.apk", Updater.pickApk(apks, listOf("arm64-v8a", "armeabi-v7a")) { it })
        assertEquals("holt-web-2026.2.0-armeabi-v7a.apk", Updater.pickApk(apks, listOf("armeabi-v7a", "armeabi")) { it })
    }

    @Test
    fun otherwiseOneForEveryProcessor() {
        val old = listOf("holt-web-1.0.0.apk")
        assertEquals("holt-web-1.0.0.apk", Updater.pickApk(old, listOf("arm64-v8a")) { it })
        assertNull(Updater.pickApk(apks, listOf("x86_64")) { it })
        assertNull(Updater.pickApk(emptyList<String>(), listOf("arm64-v8a")) { it })
    }

    @Test
    fun notTheOneForInstallingWithACode() {
        val release = apks + Updater.TV_APK
        assertEquals("holt-web-2026.2.0-arm64-v8a.apk", Updater.pickApk(release, listOf("arm64-v8a", "armeabi-v7a")) { it })
        assertEquals("holt-web-2026.2.0-armeabi-v7a.apk", Updater.pickApk(release, listOf("armeabi-v7a")) { it })
        assertNull(Updater.pickApk(release, listOf("x86_64")) { it })
    }

    @Test
    fun releaseNotesWithoutMarkdown() {
        val body = """
            ## What's new
            ### Videos
            - **OK** plays and pauses
            * seek 10 s



            **Full changelog**: https://example.com
            **Full Changelog**: https://github.com/x/y/compare/a...b

            <!-- checksums -->
            **SHA-256**

            ```
            0123abcd  holt-web-1.0.0-arm64-v8a.apk
            ```
        """.trimIndent()
        assertEquals(
            "What's new\nVideos\n• OK plays and pauses\n• seek 10 s\n\nFull changelog: https://example.com",
            Updater.cleanNotes(body),
        )
    }
}
