package com.example.rafiqalquran.ui.quran

import androidx.compose.runtime.saveable.SaverScope
import com.example.rafiqalquran.data.quran.QuranNavigator
import com.example.rafiqalquran.data.quran.QuranReference
import com.example.rafiqalquran.data.quran.QuranTestAssets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The Go To selections: every choice must fold into the corpus, and every resolved position must be
 * a verse the bundled edition actually has.
 */
@RunWith(RobolectricTestRunner::class)
class GoToStateTest {

    private val navigator: QuranNavigator get() = QuranNavigator(QuranTestAssets.content)

    @Test
    fun selectingASurahFoldsTheAyahIntoIt() {
        val state = GoToState(surah = 2, ayah = 286).withSurah(navigator, 1)

        assertEquals(1, state.surah)
        assertEquals("surah 1 has seven ayahs, so 286 cannot survive the move", 7, state.ayah)
    }

    @Test
    fun selectingASurahClampsToTheCorpus() {
        assertEquals(114, GoToState().withSurah(navigator, 500).surah)
        assertEquals(1, GoToState().withSurah(navigator, 0).surah)
        assertEquals(1, GoToState().withSurah(navigator, -3).surah)
    }

    @Test
    fun selectingAnAyahClampsToItsSurah() {
        val surahTwo = GoToState().withSurah(navigator, 2)

        assertEquals(286, surahTwo.withAyah(navigator, 9999).ayah)
        assertEquals(1, surahTwo.withAyah(navigator, 0).ayah)
        assertEquals(255, surahTwo.withAyah(navigator, 255).ayah)
    }

    @Test
    fun juzHizbAndQuarterSelectionsClampToTheirCounts() {
        val state = GoToState()

        assertEquals(30, state.withJuz(navigator, 99).juz)
        assertEquals(1, state.withJuz(navigator, 0).juz)
        assertEquals(60, state.withHizb(navigator, 99).hizb)
        assertEquals(1, state.withHizb(navigator, 0).hizb)
        assertEquals(240, state.withQuarter(navigator, 999).quarter)
        assertEquals(1, state.withQuarter(navigator, 0).quarter)
    }

    @Test
    fun resolvesTheSurahAndAyahSelectionToThatVerse() {
        val state = GoToState().withSurah(navigator, 2).withAyah(navigator, 255)

        assertEquals(QuranReference(2, 255), state.surahReference(navigator))
    }

    @Test
    fun resolvesJuzHizbAndQuarterToTheirPublishedStarts() {
        val state = GoToState().withJuz(navigator, 2).withHizb(navigator, 3).withQuarter(navigator, 9)

        assertEquals(navigator.firstReferenceOfJuz(2), state.juzReference(navigator))
        assertEquals(navigator.firstReferenceOfHizb(3), state.hizbReference(navigator))
        assertEquals(navigator.firstReferenceOfQuarter(9), state.quarterReference(navigator))
        assertEquals(QuranReference(1, 1), state.withJuz(navigator, 1).juzReference(navigator))
    }

    @Test
    fun everyResolvedTargetExistsInTheCorpus() {
        val content = QuranTestAssets.content
        (1..30).forEach { juz ->
            val reference = GoToState().withJuz(navigator, juz).juzReference(navigator)
            assertEquals("juz $juz", reference, reference?.let { content.ayah(it)?.reference })
        }
        (1..60).forEach { hizb ->
            val reference = GoToState().withHizb(navigator, hizb).hizbReference(navigator)
            assertEquals("hizb $hizb", reference, reference?.let { content.ayah(it)?.reference })
        }
        (1..240).forEach { quarter ->
            val reference = GoToState().withQuarter(navigator, quarter).quarterReference(navigator)
            assertEquals("quarter $quarter", reference, reference?.let { content.ayah(it)?.reference })
        }
    }

    @Test
    fun saverRoundTripsEverySelection() {
        val state = GoToState(surah = 36, ayah = 58, juz = 23, hizb = 45, quarter = 179)

        val scope = object : SaverScope {
            override fun canBeSaved(value: Any): Boolean = true
        }
        val saved = with(GoToState.Saver) { scope.save(state) }
        val restored = saved?.let { GoToState.Saver.restore(it) }

        assertEquals(state, restored)
    }

    @Test
    fun anEmptyStateStartsAtTheOpeningOfTheMushaf() {
        assertEquals(QuranReference(1, 1), GoToState().surahReference(navigator))
    }

    @Test
    fun anUnknownSurahResolvesToNothingRatherThanAnInvalidVerse() {
        assertNull(GoToState(surah = 0).surahReference(navigator))
        assertNull(GoToState(surah = 115).surahReference(navigator))
    }
}
