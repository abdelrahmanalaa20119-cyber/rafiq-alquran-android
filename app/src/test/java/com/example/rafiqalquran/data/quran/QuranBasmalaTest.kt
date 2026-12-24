package com.example.rafiqalquran.data.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The Basmala is display-only: it is never stored as a verse and never renumbered.
 *
 * Surah 1 already starts with the Basmala as 1:1, surah 9 has none, and every other surah gets the
 * exact 1:1 text rendered before its first ayah.
 */
@RunWith(RobolectricTestRunner::class)
class QuranBasmalaTest {

    private val content: QuranContent get() = QuranTestAssets.content

    @Test
    fun basmalaComesFromTheCanonicalFirstVerse() {
        val first = content.ayah(QuranCanonical.BASMALA_SOURCE)
        assertNotNull(first)
        assertEquals(first!!.text, content.basmalaText)
        // Checked by codepoint so the expectation cannot be "fixed" by a normalising editor.
        assertEquals(39, content.basmalaText.length)
        assertEquals(
            listOf('\u0628', '\u0650', '\u0633', '\u0652', '\u0645', '\u0650'),
            content.basmalaText.take(6).toList(),
        )
    }

    @Test
    fun surahOneHasNoSeparateBasmala() {
        assertEquals(SurahOpening.None, content.openingOf(1))
    }

    @Test
    fun surahTwoIsOpenedWithTheDisplayOnlyBasmala() {
        assertEquals(SurahOpening.Basmala(content.basmalaText), content.openingOf(2))
        // The opening is not glued onto ayah 1 of the surah.
        assertEquals(
            listOf('\u0627', '\u0644', '\u0653', '\u0645', '\u0653'),
            content.ayah(2, 1)!!.text.toList(),
        )
        assertNotEquals(content.basmalaText, content.ayah(2, 1)?.text)
    }

    @Test
    fun surahNineHasNoBasmala() {
        assertEquals(SurahOpening.None, content.openingOf(9))
        assertFalse(content.ayahsOf(9).any { it.text.startsWith(content.basmalaText) })
    }

    @Test
    fun surahTenIsOpenedWithTheDisplayOnlyBasmala() {
        assertEquals(SurahOpening.Basmala(content.basmalaText), content.openingOf(10))
    }

    @Test
    fun surahsNinetyFiveAndNinetySevenUseTheUnmodifiedFirstVerseText() {
        // The plain-text export of this corpus spells these two openings with a shadda; the
        // canonical XML does not, and the app must not invent that variant.
        listOf(95, 97).forEach { surah ->
            val opening = content.openingOf(surah)
            assertEquals(SurahOpening.Basmala(content.basmalaText), opening)
            assertEquals(content.ayah(1, 1)?.text, (opening as SurahOpening.Basmala).text)
            assertFalse(content.ayahsOf(surah).first().text.startsWith(content.basmalaText))
        }
    }

    @Test
    fun basmalaInsideTheAntsVerseStaysPartOfThatAyah() {
        val ayah = content.ayah(27, 30)
        assertTrue(ayah!!.text.contains(content.basmalaText))
        assertEquals(SurahOpening.Basmala(content.basmalaText), content.openingOf(27))
    }

    @Test
    fun onlyTheFirstVerseEqualsTheBasmala() {
        val matches = content.ayahs.filter { it.text == content.basmalaText }
        assertEquals(listOf(QuranReference(1, 1)), matches.map(QuranAyah::reference))
    }

    @Test
    fun everySurahExceptOneAndNineIsOpenedWithTheBasmala() {
        val opened = (1..114).filter { content.openingOf(it) is SurahOpening.Basmala }
        assertEquals((2..8).toList() + (10..114).toList(), opened)
        assertEquals(112, opened.size)
    }

    @Test
    fun theBasmalaNeverChangesTheVerseCount() {
        assertEquals(6236, content.ayahCount)
        assertEquals(6236, content.ayahs.map(QuranAyah::reference).toSet().size)
        assertEquals(7, content.ayahsOf(1).size)
        assertEquals(286, content.ayahsOf(2).size)
    }

    @Test
    fun policyRejectsSurahsOutsideTheCorpus() {
        assertThrows(IllegalArgumentException::class.java) { BasmalaPolicy.openingFor(0, "x") }
        assertThrows(IllegalArgumentException::class.java) { BasmalaPolicy.openingFor(115, "x") }
    }
}
