package com.example.rafiqalquran.data.quran

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DailyVerseSelectorTest {

    private val content = QuranTestAssets.content

    @Test
    fun selectedTextIsTheExactBundledUthmaniText() {
        val date = LocalDate.of(2026, 12, 30)
        val verse = DailyVerseSelector.forDate(content, date)

        assertNotNull(verse)
        val canonical = content.ayah(requireNotNull(verse).reference)
        assertNotNull(canonical)
        assertEquals(canonical!!.text, verse.text)
        assertEquals(content.surah(canonical.surah)!!.nameArabic, verse.surahNameArabic)
    }

    @Test
    fun theSameLocalDateAlwaysReturnsTheSameVerse() {
        val date = LocalDate.of(2026, 6, 15)

        assertEquals(
            DailyVerseSelector.forDate(content, date),
            DailyVerseSelector.forDate(content, date),
        )
    }

    @Test
    fun aLaterDateProducesADifferentSelection() {
        val first = DailyVerseSelector.forDate(content, LocalDate.of(2026, 6, 15))
        val next = DailyVerseSelector.forDate(content, LocalDate.of(2026, 6, 16))

        assertNotNull(first)
        assertNotNull(next)
        assertNotEquals(first!!.reference, next!!.reference)
    }

    @Test
    fun everySelectionResolvesToARealCanonicalReference() {
        var date = LocalDate.of(2026, 1, 1)
        repeat(30) {
            val verse = DailyVerseSelector.forDate(content, date)
            assertNotNull(verse)
            assertEquals(content.ayah(verse!!.reference)?.text, verse.text)
            date = date.plusDays(1)
        }
    }
}
