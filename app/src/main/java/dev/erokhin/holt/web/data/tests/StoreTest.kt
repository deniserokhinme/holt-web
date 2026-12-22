package dev.erokhin.holt.web.data.tests

import androidx.test.core.app.ApplicationProvider
import dev.erokhin.holt.web.data.Store
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StoreTest {
    private val store = Store(ApplicationProvider.getApplicationContext())

    @After
    fun close() = store.close()

    private fun urls() = store.history().map { it.url }

    @Test
    fun revisitingTheSamePageRightAwayKeepsOneEntry() {
        store.addVisit("https://a.com", "")
        store.addVisit("https://a.com", "A")
        val history = store.history()
        assertEquals(1, history.size)
        assertEquals("A", history.single().title)
    }

    @Test
    fun aPageWithoutATitleIsNamedByItsAddress() {
        store.addVisit("https://a.com", " ")
        assertEquals("https://a.com", store.history().single().title)
    }

    @Test
    fun anotherPageInBetweenMakesANewEntry() {
        store.addVisit("https://a.com", "A")
        store.addVisit("https://b.com", "B")
        store.addVisit("https://a.com", "A")
        assertEquals(3, store.history().size)
    }

    @Test
    fun recentIsUniqueAndNewestFirst() {
        store.addVisit("https://a.com", "A")
        Thread.sleep(2)
        store.addVisit("https://b.com", "B")
        Thread.sleep(2)
        store.addVisit("https://a.com", "A")
        assertEquals(listOf("https://a.com", "https://b.com"), store.recent(5).map { it.url })
        assertEquals(listOf("https://a.com"), store.recent(1).map { it.url })
    }

    @Test
    fun searchFindsAddressesAndTitles() {
        store.addVisit("https://en.wikipedia.org/wiki/Television", "Television")
        store.addVisit("https://news.example", "Daily news")
        assertEquals(listOf("https://en.wikipedia.org/wiki/Television"), store.history("wikipedia").map { it.url })
        assertEquals(listOf("https://news.example"), store.history("daily").map { it.url })
    }

    @Test
    fun clearingFromATime() {
        store.addVisit("https://a.com", "A")
        store.addVisit("https://b.com", "B")
        val later = System.currentTimeMillis() + 60_000
        assertEquals(0, store.countHistory(later))
        assertEquals(0, store.clearHistory(since = later))
        assertEquals(2, store.countHistory(0))
        assertEquals(2, store.clearHistory())
        assertTrue(urls().isEmpty())
    }

    @Test
    fun autoClearDeletesOnlyOlderVisits() {
        store.addVisit("https://a.com", "A")
        store.addVisit("https://b.com", "B")
        assertEquals(0, store.clearHistoryBefore(0))
        assertEquals(2, store.countHistory(0))
        assertEquals(2, store.clearHistoryBefore(System.currentTimeMillis() + 60_000))
        assertTrue(urls().isEmpty())
    }

    @Test
    fun deletingOneVisit() {
        store.addVisit("https://a.com", "A")
        store.addVisit("https://b.com", "B")
        store.deleteVisit(store.history().first { it.url == "https://a.com" })
        assertEquals(listOf("https://b.com"), urls())
    }

    @Test
    fun likes() {
        assertFalse(store.isLiked("https://a.com"))
        store.setLiked("https://a.com", "A", liked = true)
        store.setLiked("https://a.com", "A again", liked = true)
        assertTrue(store.isLiked("https://a.com"))
        assertEquals(listOf("A again"), store.likes().map { it.title })
        assertEquals(1, store.likes("again").size)
        assertTrue(store.likes("zzz").isEmpty())
        store.setLiked("https://a.com", "", liked = false)
        assertFalse(store.isLiked("https://a.com"))
    }

    @Test
    fun aNewTitleReachesHistoryAndLikes() {
        store.addVisit("https://a.com", "Loading…")
        store.setLiked("https://a.com", "Loading…", liked = true)
        assertTrue(store.updateTitle("https://a.com", "A"))
        assertEquals("A", store.history().single().title)
        assertEquals("A", store.likes().single().title)
        // The same title again, or a page that isn't liked: the likes didn't change.
        assertFalse(store.updateTitle("https://a.com", "A"))
        store.addVisit("https://b.com", "")
        assertFalse(store.updateTitle("https://b.com", "B"))
    }

    @Test
    fun recentShowsTheLatestVisitsTitle() {
        store.addVisit("https://a.com", "Old")
        Thread.sleep(2)
        store.addVisit("https://b.com", "B")
        Thread.sleep(2)
        store.addVisit("https://a.com", "New")
        val a = store.recent(5).first()
        assertEquals("https://a.com", a.url)
        assertEquals("New", a.title)
    }
}
