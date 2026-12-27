package com.example.rafiqalquran.ui.quran

import androidx.compose.runtime.saveable.SaverScope
import com.example.rafiqalquran.data.quran.QuranReference
import org.junit.Assert.assertEquals
import org.junit.Test

/** Navigation rules for the page-image Mushaf reader and its return paths. */
class MushafNavigationTest {

    @Test
    fun openingTheMushafReturnsHomeOnBack() {
        val state = QuranNavigationState().openMushaf(page = 42)

        assertEquals(QuranScreen.Mushaf, state.screen)
        assertEquals(42, state.mushafPage)
        assertEquals(QuranScreen.Home, state.back().screen)
    }

    @Test
    fun anAyahOpenedFromTheMushafReturnsToTheMushafAtTheSamePage() {
        val state = QuranNavigationState()
            .openMushaf(page = 300)
            .goTo(QuranReference(2, 255))

        assertEquals(QuranScreen.Reader, state.screen)
        assertEquals(QuranReference(2, 255), state.readerTarget)

        val back = state.back()
        assertEquals("back from the text reader returns to the Mushaf", QuranScreen.Mushaf, back.screen)
        assertEquals("and keeps the page the user was on", 300, back.mushafPage)
    }

    @Test
    fun movingInsideTheMushafKeepsItsEntryPoint() {
        val state = QuranNavigationState().openMushaf(page = 1).mushafTo(page = 145)

        assertEquals(QuranScreen.Mushaf, state.screen)
        assertEquals(145, state.mushafPage)
        assertEquals(QuranScreen.Home, state.back().screen)
    }

    @Test
    fun saverRoundTripsTheMushafPage() {
        val scope = SaverScope { true }
        val state = QuranNavigationState().openMushaf(page = 604)

        val saved = with(QuranNavigationState.Saver) { scope.save(state) }
        val restored = QuranNavigationState.Saver.restore(checkNotNull(saved))

        assertEquals(QuranScreen.Mushaf, restored?.screen)
        assertEquals(604, restored?.mushafPage)
    }
}
