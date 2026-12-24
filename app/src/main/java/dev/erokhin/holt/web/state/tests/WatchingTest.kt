package dev.erokhin.holt.web.state.tests

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.view.KeyEvent
import androidx.test.core.app.ApplicationProvider
import dev.erokhin.holt.web.data.Store
import dev.erokhin.holt.web.engine.PageHelper.VideoProgress
import dev.erokhin.holt.web.input.Press
import dev.erokhin.holt.web.state.Watching
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WatchingTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val store = Store(context)
    private val seeks = mutableListOf<Double>()
    private val watching = Watching(store).apply { seek = { seeks += it } }

    @After
    fun close() = store.close()

    private fun play(time: Double, duration: Double = 2700.0, playing: Boolean = true, url: String = URL, incognito: Boolean = false, now: Long = 0L) =
        watching.onProgress(url, "Episode 3", incognito, current = true, VideoProgress(time, duration, playing), now)

    private fun ok(action: Int) = Press.of(KeyEvent(action, KeyEvent.KEYCODE_DPAD_CENTER))

    @Test
    fun theFirstMinuteIsNotRemembered() {
        play(30.0)
        assertNull(store.watching(URL))
        play(75.0)
        assertEquals(75.0, store.watching(URL)!!.position, 0.0)
        assertEquals("Episode 3", store.watching(URL)!!.title)
    }

    @Test
    fun shortVideosAndIncognitoAreNotRemembered() {
        play(100.0, incognito = true)
        assertNull(store.watching(URL))
        watching.enabled = { false }
        play(100.0)
        assertNull(store.watching(URL))
    }

    @Test
    fun theEndForgetsIt() {
        play(600.0)
        play(2650.0)
        assertNull(store.watching(URL))
        assertTrue(watching.list().isEmpty())
    }

    @Test
    fun startingEarlierOffersToJumpAndOkDoesIt() {
        store.saveWatching(URL, "Episode 3", 1421.0, 2700.0)
        play(3.0, now = 1_000L)
        val offer = watching.offerShown(1_000L)
        assertNotNull(offer)
        assertEquals(1421.0, offer!!.position, 0.0)
        // Playing on from the start doesn't overwrite it while the question is up.
        play(80.0, now = 2_000L)
        assertEquals(1421.0, store.watching(URL)!!.position, 0.0)

        assertTrue(watching.onKey(ok(KeyEvent.ACTION_DOWN), now = 3_000L))
        assertTrue(watching.onKey(ok(KeyEvent.ACTION_UP), now = 3_100L))
        assertEquals(listOf(1421.0), seeks)
        assertNull(watching.offer)
        // Asked once per visit.
        play(5.0, now = 4_000L)
        assertNull(watching.offerShown(4_000L))
    }

    @Test
    fun theOfferGoesAwayAndOkIsTheCursorsAgain() {
        store.saveWatching(URL, "Episode 3", 1421.0, 2700.0)
        play(3.0, now = 0L)
        val later = Watching.OFFER_MS + 1
        assertNull(watching.offerShown(later))
        assertFalse(watching.onKey(ok(KeyEvent.ACTION_DOWN), now = later))
        // From then on the new position counts.
        play(90.0, now = later)
        assertEquals(90.0, store.watching(URL)!!.position, 0.0)
    }

    @Test
    fun aPausedStartOrOneNearTheSavedTimeIsNotAsked() {
        store.saveWatching(URL, "Episode 3", 1421.0, 2700.0)
        play(3.0, playing = false)
        assertNull(watching.offer)
        play(1400.0)
        assertNull(watching.offer)
    }

    @Test
    fun aContinueCardJumpsWithoutAsking() {
        store.saveWatching(URL, "Episode 3", 1421.0, 2700.0)
        watching.continueOn(URL)
        play(0.5)
        assertEquals(listOf(1421.0), seeks)
        assertNull(watching.offer)
    }

    @Test
    fun anotherPageStartsAfresh() {
        store.saveWatching(URL, "Episode 3", 1421.0, 2700.0)
        play(3.0)
        watching.onPageChanged()
        assertNull(watching.offer)
        play(3.0, now = 10L)
        assertNotNull(watching.offerShown(10L))
    }

    @Test
    fun theListIsNewestFirstAndClears() {
        store.saveWatching("https://a.tv/1", "A", 100.0, 2000.0, time = 1L)
        store.saveWatching("https://a.tv/2", "B", 200.0, 2000.0, time = 2L)
        assertEquals(listOf("B", "A"), watching.list().map { it.title })
        assertEquals(0.1f, watching.list().first().fraction, 0.001f)
        assertEquals(2, watching.clear())
        assertTrue(watching.list().isEmpty())
    }

    @Test
    fun anOldDatabaseGetsTheTable() {
        store.close()
        context.deleteDatabase("holtweb.db")
        val path = context.getDatabasePath("holtweb.db").apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(path, null).use { db ->
            db.execSQL("CREATE TABLE history (id INTEGER PRIMARY KEY AUTOINCREMENT, url TEXT NOT NULL, title TEXT NOT NULL, time INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE likes (url TEXT PRIMARY KEY, title TEXT NOT NULL, time INTEGER NOT NULL)")
            db.execSQL("INSERT INTO likes VALUES ('https://a.com', 'A', 1)")
            db.version = 1
        }
        Store(context).use { upgraded ->
            assertTrue(upgraded.isLiked("https://a.com"))
            upgraded.saveWatching(URL, "E", 100.0, 2000.0)
            assertEquals(100.0, upgraded.watching(URL)!!.position, 0.0)
        }
    }

    private companion object {
        const val URL = "https://series.example/show/s1e3"
    }
}
