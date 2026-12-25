package com.example.rafiqalquran.data.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Movement across the whole Quran, checked against the real corpus.
 *
 * The boundaries are asserted against the published metadata rather than against literal verse
 * numbers, so the test would fail if the navigator started inventing its own layout.
 */
@RunWith(RobolectricTestRunner::class)
class QuranNavigatorTest {

    private val content: QuranContent get() = QuranTestAssets.content
    private val navigator: QuranNavigator get() = QuranNavigator(content)

    @Test
    fun previousAndNextSurahAreAdjacent() {
        assertEquals(2, navigator.nextSurah(1))
        assertEquals(1, navigator.previousSurah(2))
        assertEquals(114, navigator.nextSurah(113))
        assertEquals(113, navigator.previousSurah(114))
    }

    @Test
    fun theEndsOfTheMushafHaveNoNeighbour() {
        assertNull("surah 1 has no previous surah", navigator.previousSurah(1))
        assertNull("surah 114 has no next surah", navigator.nextSurah(114))
        assertNull(navigator.nextSurah(115))
        assertNull(navigator.previousSurah(0))
    }

    @Test
    fun firstAyahOfEverySurahExists() {
        (1..navigator.surahCount).forEach { surah ->
            val first = navigator.firstAyahOf(surah)
            assertNotNull("surah $surah must have a first ayah", first)
            assertEquals(surah, first?.surah)
            assertEquals(1, first?.ayah)
        }
    }

    @Test
    fun clampedAyahStaysInsideTheSurah() {
        assertEquals(1, navigator.clampedAyah(2, 0))
        assertEquals(1, navigator.clampedAyah(2, -5))
        assertEquals(286, navigator.clampedAyah(2, 9999))
        assertEquals(7, navigator.clampedAyah(1, 7))
        assertNull("an unknown surah has no ayah range", navigator.clampedAyah(115, 1))
    }

    @Test
    fun referenceIsOnlyReturnedForARealVerse() {
        assertEquals(QuranReference(2, 255), navigator.reference(2, 255))
        assertEquals(QuranReference(1, 7), navigator.reference(1, 999))
        assertNull(navigator.reference(115, 1))
    }

    @Test
    fun juzStartsComeFromThePublishedMetadata() {
        val juzs = content.metadata.juzs
        assertEquals(30, navigator.juzCount)
        assertEquals(30, juzs.size)
        assertEquals(QuranReference(1, 1), navigator.firstReferenceOfJuz(1))
        (1..30).forEach { juz ->
            assertEquals("juz $juz", juzs[juz - 1].start, navigator.firstReferenceOfJuz(juz))
        }
        assertNull(navigator.firstReferenceOfJuz(0))
        assertNull(navigator.firstReferenceOfJuz(31))
    }

    @Test
    fun aJuzBoundaryBelongsToItsOwnJuzAndTheVerseBeforeItDoesNot() {
        (2..30).forEach { juz ->
            val start = navigator.firstReferenceOfJuz(juz) ?: error("juz $juz has no start")
            assertEquals(juz, navigator.juzOf(start)?.index)

            val ordinal = content.ordinalOf(start) ?: error("$start is not in the corpus")
            val before = content.referenceAt(ordinal - 1) ?: error("$start has no predecessor")
            assertEquals("the verse before juz $juz", juz - 1, navigator.juzOf(before)?.index)
        }
    }

    @Test
    fun hizbStartsAreEveryFourthPublishedQuarter() {
        val quarters = content.metadata.hizbQuarters
        assertEquals(240, navigator.quarterCount)
        assertEquals(60, navigator.hizbCount)
        assertEquals(QuranReference(1, 1), navigator.firstReferenceOfHizb(1))
        (1..60).forEach { hizb ->
            assertEquals(
                "hizb $hizb must start at its first quarter",
                quarters[(hizb - 1) * 4].start,
                navigator.firstReferenceOfHizb(hizb),
            )
        }
        assertNull(navigator.firstReferenceOfHizb(0))
        assertNull(navigator.firstReferenceOfHizb(61))
    }

    @Test
    fun quarterStartsComeFromThePublishedMetadata() {
        val quarters = content.metadata.hizbQuarters
        assertEquals(QuranReference(1, 1), navigator.firstReferenceOfQuarter(1))
        (1..240).forEach { quarter ->
            assertEquals(quarters[quarter - 1].start, navigator.firstReferenceOfQuarter(quarter))
        }
        assertNull(navigator.firstReferenceOfQuarter(0))
        assertNull(navigator.firstReferenceOfQuarter(241))
    }

    @Test
    fun hizbAndQuarterLookupsAgree() {
        (1..240).forEach { quarter ->
            val hizb = navigator.hizbOfQuarter(quarter)
            assertEquals("quarter $quarter", (quarter - 1) / 4 + 1, hizb)

            val start = navigator.firstReferenceOfQuarter(quarter) ?: error("no start")
            assertEquals(hizb, navigator.hizbOf(start))
            assertEquals(quarter, navigator.quarterOf(start)?.index)
        }
        assertNull(navigator.hizbOfQuarter(0))
        assertNull(navigator.hizbOfQuarter(241))
    }

    @Test
    fun everyQuarterStartIsInsideTheHizbItIsReportedIn() {
        (1..60).forEach { hizb ->
            val start = navigator.firstReferenceOfHizb(hizb) ?: error("hizb $hizb has no start")
            assertEquals(hizb, navigator.hizbOf(start))
        }
    }
}
