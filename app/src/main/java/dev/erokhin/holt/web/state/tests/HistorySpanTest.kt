package dev.erokhin.holt.web.state.tests

import dev.erokhin.holt.web.state.HistorySpan
import java.util.Calendar
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class HistorySpanTest {
    private val zone = TimeZone.getDefault()

    @Before
    fun berlin() = TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"))

    @After
    fun restore() = TimeZone.setDefault(zone)

    /** 12 Dec 2026, 15:30:20.5 in Berlin. */
    private val now = Calendar.getInstance(TimeZone.getTimeZone("Europe/Berlin")).apply {
        set(2026, Calendar.DECEMBER, 12, 15, 30, 20)
        set(Calendar.MILLISECOND, 500)
    }.timeInMillis

    @Test
    fun todayStartsAtMidnight() {
        val midnight = Calendar.getInstance(TimeZone.getTimeZone("Europe/Berlin")).apply {
            set(2026, Calendar.DECEMBER, 12, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(midnight, HistorySpan.TODAY.since(now))
    }

    @Test
    fun weekAndMonthAreWholeDaysBack() {
        val day = 24 * 60 * 60 * 1000L
        assertEquals(now - 7 * day, HistorySpan.WEEK.since(now))
        assertEquals(now - 30 * day, HistorySpan.MONTH.since(now))
    }

    @Test
    fun allIsEverything() = assertEquals(0L, HistorySpan.ALL.since(now))
}
