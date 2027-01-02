package dev.erokhin.holt.web.state.tests

import dev.erokhin.holt.web.state.SettingsController.Companion.isChristmasSeason
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The Christmas vibe shows from December 1 to January 7. */
class ChristmasSeasonTest {
    @Test
    fun decemberAndTheFirstWeekOfJanuary() {
        assertTrue(isChristmasSeason(LocalDate.of(2026, 12, 1)))
        assertTrue(isChristmasSeason(LocalDate.of(2026, 12, 31)))
        assertTrue(isChristmasSeason(LocalDate.of(2027, 1, 1)))
        assertTrue(isChristmasSeason(LocalDate.of(2027, 1, 7)))
    }

    @Test
    fun notTheRestOfTheYear() {
        assertFalse(isChristmasSeason(LocalDate.of(2027, 1, 8)))
        assertFalse(isChristmasSeason(LocalDate.of(2027, 7, 15)))
        assertFalse(isChristmasSeason(LocalDate.of(2026, 11, 30)))
    }
}
