package com.example.rafiqalquran.data.dhikr

import com.example.rafiqalquran.data.reading.ReadingActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyJourneyTest {

    @Test
    fun usesTheActualReadingAndDhikrValues() {
        val reading = ReadingActivity(
            todayEpochDay = 10L,
            todayPages = setOf(1, 2),
            goalPages = 2,
            currentStreak = 4,
            bestStreak = 7,
            completedDays = 9,
        )
        val dhikr = DhikrActivity(
            todayEpochDay = 10L,
            entry = DailyDhikrCatalog.entries[1],
            count = 25,
        )

        val journey = DailyJourney.from(reading, dhikr)

        assertEquals(2, journey.pagesVisited)
        assertEquals(2, journey.goalPages)
        assertTrue(journey.goalMet)
        assertEquals(4, journey.currentStreak)
        assertEquals(25, journey.dhikrCount)
        assertEquals(100, journey.dhikrTarget)
        assertTrue(journey.dhikrReadable)
    }

    @Test
    fun noTargetIsNotInventedForAnEntryWithoutOne() {
        val dhikr = DhikrActivity(
            todayEpochDay = 10L,
            entry = DailyDhikrCatalog.entries[0],
            count = 3,
        )

        val journey = DailyJourney.from(ReadingActivity.empty(epochDay = 10L), dhikr)

        assertEquals(3, journey.dhikrCount)
        assertNull(journey.dhikrTarget)
    }

    @Test
    fun missingOrUnreadableDhikrHasAnHonestEmptyState() {
        val reading = ReadingActivity.empty(epochDay = 10L)

        val missing = DailyJourney.from(reading, null)
        assertNull(missing.dhikrCount)
        assertNull(missing.dhikrTarget)
        assertFalse(missing.dhikrReadable)

        val unreadable = DailyJourney.from(
            reading,
            DhikrActivity(
                todayEpochDay = 10L,
                entry = DailyDhikrCatalog.entries[1],
                count = 0,
                isReadable = false,
            ),
        )
        assertNull(unreadable.dhikrCount)
        assertNull(unreadable.dhikrTarget)
        assertFalse(unreadable.dhikrReadable)
    }

    @Test
    fun emptyReadingStateDoesNotInventPagesOrAStreak() {
        val journey = DailyJourney.from(ReadingActivity.empty(epochDay = 10L), null)

        assertEquals(0, journey.pagesVisited)
        assertEquals(2, journey.goalPages)
        assertFalse(journey.goalMet)
        assertEquals(0, journey.currentStreak)
    }
}
