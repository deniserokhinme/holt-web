package dev.erokhin.holt.web.data.tests

import dev.erokhin.holt.web.data.SiteZooms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SiteZoomsTest {
    private var saved = ""
    private fun zooms(default: Float = 1f) = SiteZooms(saved, save = { saved = it }, default = default)

    @Test
    fun aSiteKeepsItsZoomAcrossRestarts() {
        zooms().set("example.com", 1.3f)
        assertEquals(1.3f, zooms().of("example.com"))
        assertEquals(1f, zooms().of("other.org"))
    }

    @Test
    fun sitesWithoutTheirOwnZoomFollowTheDefault() {
        val z = zooms(default = 0.7f)
        z.set("example.com", 1.2f)
        assertEquals(0.7f, z.of("other.org"))
        z.default = 0.8f
        assertEquals(0.8f, z.of("other.org"))
        assertEquals(1.2f, z.of("example.com"))
    }

    @Test
    fun zoomingBackToTheDefaultForgetsTheSite() {
        val z = zooms(default = 0.7f)
        z.set("example.com", 1.2f)
        assertEquals(0.7f, z.reset("example.com"))
        assertNull(z.own("example.com"))
        assertEquals("", saved)
    }

    @Test
    fun zoomIsRoundedAndKeptInRange() {
        val z = zooms()
        assertEquals(0.5f, z.set("a.com", 0.1f))
        assertEquals(2f, z.set("a.com", 5f))
        // 0.9 + 0.1 in floats is a bit off; it's stored as 1.0, so the site follows the default.
        assertEquals(1f, z.set("a.com", 0.9f + 0.1f))
        assertNull(z.own("a.com"))
        assertEquals(1.1f, z.set("a.com", 1.0999999f))
    }

    @Test
    fun brokenSavedTextIsSkipped() {
        saved = "good.com=1.5;=2;bad.com=x;;noequals"
        val z = zooms()
        assertEquals(1.5f, z.of("good.com"))
        assertEquals(1f, z.of("bad.com"))
    }

    @Test
    fun withoutHistoryZoomsAreNotWrittenDown() {
        val z = SiteZooms(saved, save = { saved = it }, keep = { false })
        assertEquals(1.3f, z.set("example.com", 1.3f))
        assertEquals(1.3f, z.of("example.com"))
        assertEquals("", saved)
    }

    @Test
    fun clearingForgetsEverySite() {
        val z = zooms()
        z.set("example.com", 1.3f)
        z.clear()
        assertEquals(1f, z.of("example.com"))
        assertEquals(1f, zooms().of("example.com"))
    }

    @Test
    fun theOldestSitesGoWhenThereAreTooMany() {
        val z = zooms()
        repeat(SiteZooms.MAX_SITES + 1) { z.set("site$it.com", 1.5f) }
        assertNull(z.own("site0.com"))
        assertEquals(1.5f, z.of("site${SiteZooms.MAX_SITES}.com"))
    }
}
