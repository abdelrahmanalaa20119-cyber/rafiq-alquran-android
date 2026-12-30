package com.example.rafiqalquran.ui.quran.prayer

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrayerFormattingTest {

    private val zone = ZoneId.of("Africa/Cairo")

    @Test
    fun timeUsesArabicIndicDigitsInTheLocationZone() {
        val instant = ZonedDateTime.of(2026, 6, 15, 5, 7, 0, 0, zone)
            .toInstant()
            .toEpochMilli()

        assertEquals("٠٥:٠٧", formatPrayerTime(instant, zone))
    }

    @Test
    fun countdownRoundsUpToTheNextMinute() {
        val remaining = remainingTime(nowMillis = 1_000L, targetMillis = 61_000L)

        assertFalse(remaining.isNow)
        assertEquals(0, remaining.hours)
        assertEquals(1, remaining.minutes)
    }

    @Test
    fun countdownReportsNowAtOrAfterTheTarget() {
        assertTrue(remainingTime(nowMillis = 61_000L, targetMillis = 61_000L).isNow)
        assertTrue(remainingTime(nowMillis = 62_000L, targetMillis = 61_000L).isNow)
    }

    @Test
    fun dateIsRenderedInArabic() {
        val formatted = formatPrayerDate(LocalDate.of(2026, 6, 15))

        assertTrue(formatted.contains("٢٠٢٦"))
        assertTrue(formatted.contains("يونيو") || formatted.contains("يونيه"))
    }
}
