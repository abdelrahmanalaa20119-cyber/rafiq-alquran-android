package com.example.rafiqalquran.ui.quran

import com.example.rafiqalquran.data.quran.RevelationType
import com.example.rafiqalquran.data.quran.SurahInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The index filter is local metadata only: no network, no derived content. */
class QuranHomeFilterTest {

    private val surahs = listOf(
        SurahInfo(1, "الفاتحة", "Al-Faatiha", "The Opening", 7, RevelationType.MECCAN, 5, 1),
        SurahInfo(2, "البقرة", "Al-Baqara", "The Cow", 286, RevelationType.MEDINAN, 87, 40),
        SurahInfo(114, "الناس", "An-Naas", "Mankind", 6, RevelationType.MECCAN, 21, 1),
    )

    @Test
    fun emptyQueryKeepsEverySurah() {
        assertEquals(surahs, filterSurahs(surahs, ""))
        assertEquals(surahs, filterSurahs(surahs, "   "))
    }

    @Test
    fun matchesArabicName() {
        assertEquals(listOf(2), filterSurahs(surahs, "البقرة").map { it.index })
    }

    @Test
    fun matchesTransliterationIgnoringCase() {
        assertEquals(listOf(114), filterSurahs(surahs, "naas").map { it.index })
        assertEquals(listOf(114), filterSurahs(surahs, "AN-NAAS").map { it.index })
    }

    @Test
    fun matchesEnglishName() {
        assertEquals(listOf(2), filterSurahs(surahs, "cow").map { it.index })
    }

    @Test
    fun matchesSurahNumber() {
        assertEquals(listOf(114), filterSurahs(surahs, "114").map { it.index })
    }

    @Test
    fun unmatchedQueryReturnsNothing() {
        assertTrue(filterSurahs(surahs, "لا يوجد").isEmpty())
    }
}
