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

    @Test
    fun westernArabicAndPersianNumeralsFindTheSameSurah() {
        val western = filterSurahs(surahs, "2")
        val arabicIndic = filterSurahs(surahs, "\u0662")
        val persian = filterSurahs(surahs, "\u06F2")

        assertEquals(listOf(2), western.map { it.index })
        assertEquals(western, arabicIndic)
        assertEquals(western, persian)
    }

    @Test
    fun multiDigitNumeralsWorkInEveryForm() {
        assertEquals(listOf(114), filterSurahs(surahs, "114").map { it.index })
        assertEquals(listOf(114), filterSurahs(surahs, "\u0661\u0661\u0664").map { it.index })
        assertEquals(listOf(114), filterSurahs(surahs, "\u06F1\u06F1\u06F4").map { it.index })
    }

    @Test
    fun numeralSearchSurroundingWhitespaceIsIgnored() {
        assertEquals(listOf(2), filterSurahs(surahs, "  \u0662  ").map { it.index })
    }

    @Test
    fun numeralSearchDoesNotRewriteTheDisplayedNames() {
        // The matched entry must be the untouched canonical record, not a normalised copy.
        assertEquals(surahs[1], filterSurahs(surahs, "\u0662").single())
        assertEquals("البقرة", filterSurahs(surahs, "\u0662").single().nameArabic)
    }

    @Test
    fun arabicNameSearchStillWorksAfterDigitFolding() {
        assertEquals(listOf(1), filterSurahs(surahs, "الفاتحة").map { it.index })
    }
}
