package com.example.rafiqalquran.ui.quran

import androidx.compose.runtime.saveable.SaverScope
import com.example.rafiqalquran.data.quran.QuranReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * The two ways into the reader must go back to different places: a surah opened from the index (or
 * from "continue reading") returns home, a bookmark returns to the bookmark list.
 */
class QuranNavigationStateTest {

    @Test
    fun startsOnTheHomeScreen() {
        val state = QuranNavigationState()

        assertEquals(QuranScreen.Home, state.screen)
        assertNull(state.readerTarget)
    }

    @Test
    fun openingASurahFromTheIndexReturnsHomeOnBack() {
        val reader = QuranNavigationState().openSurah(18)

        assertEquals(QuranScreen.Reader, reader.screen)
        assertEquals(18, reader.readerSurah)
        assertNull("a surah opened from the index starts at its first ayah", reader.readerTarget)
        assertEquals(QuranScreen.Home, reader.back().screen)
    }

    @Test
    fun continueReadingOpensTheSavedAyahAndReturnsHomeOnBack() {
        val reader = QuranNavigationState().continueReading(QuranReference(2, 255))

        assertEquals(QuranScreen.Reader, reader.screen)
        assertEquals(QuranReference(2, 255), reader.readerTarget)
        assertEquals(QuranScreen.Home, reader.back().screen)
    }

    @Test
    fun openingABookmarkReturnsToTheBookmarkListOnBack() {
        val reader = QuranNavigationState()
            .openBookmarks()
            .openBookmark(QuranReference(36, 58))

        assertEquals(QuranScreen.Reader, reader.screen)
        assertEquals(QuranReference(36, 58), reader.readerTarget)
        assertEquals(
            "back from a bookmark must land on the bookmark list, not the index",
            QuranScreen.Bookmarks,
            reader.back().screen,
        )
    }

    @Test
    fun bookmarkReaderBackThenBookmarksBackReachesHome() {
        val state = QuranNavigationState()
            .openBookmarks()
            .openBookmark(QuranReference(1, 1))
            .back()
            .back()

        assertEquals(QuranScreen.Home, state.screen)
    }

    @Test
    fun backFromHomeChangesNothing() {
        val state = QuranNavigationState()

        assertSame(state, state.back())
    }

    @Test
    fun openingASurahClearsAPreviousBookmarkTarget() {
        val afterBookmark = QuranNavigationState()
            .openBookmarks()
            .openBookmark(QuranReference(2, 255))

        val afterIndexTap = afterBookmark.openSurah(2)

        assertNull(afterIndexTap.readerTarget)
        assertEquals(QuranScreen.Home, afterIndexTap.back().screen)
    }

    @Test
    fun saverRoundTripsEveryField() {
        val state = QuranNavigationState()
            .openBookmarks()
            .openBookmark(QuranReference(114, 6))

        val scope = object : SaverScope {
            override fun canBeSaved(value: Any): Boolean = true
        }
        val saved = with(QuranNavigationState.Saver) { scope.save(state) }
        val restored = saved?.let { QuranNavigationState.Saver.restore(it) }

        assertEquals(state, restored)
        assertEquals(QuranScreen.Bookmarks, restored?.back()?.screen)
    }

    @Test
    fun movingToTheNextSurahKeepsTheReaderAndItsBackTarget() {
        val state = QuranNavigationState().openSurah(1).readerTo(2)

        assertEquals(QuranScreen.Reader, state.screen)
        assertEquals(2, state.readerSurah)
        assertNull("a surah entered by next starts at its first ayah", state.readerTarget)
        assertEquals(QuranScreen.Home, state.back().screen)
    }

    @Test
    fun movingBetweenSurahsKeepsABookmarkOrigin() {
        val state = QuranNavigationState()
            .openBookmarks()
            .openBookmark(QuranReference(36, 58))
            .readerTo(37)

        assertEquals(37, state.readerSurah)
        assertEquals(
            "moving inside the reader must not change where back returns",
            QuranScreen.Bookmarks,
            state.back().screen,
        )
    }

    @Test
    fun goToFromTheReaderKeepsTheBackTarget() {
        val fromIndex = QuranNavigationState().openSurah(1).goTo(QuranReference(18, 10))

        assertEquals(QuranScreen.Reader, fromIndex.screen)
        assertEquals(QuranReference(18, 10), fromIndex.readerTarget)
        assertEquals(QuranScreen.Home, fromIndex.back().screen)

        val fromBookmark = QuranNavigationState()
            .openBookmarks()
            .openBookmark(QuranReference(2, 255))
            .goTo(QuranReference(50, 1))

        assertEquals(QuranReference(50, 1), fromBookmark.readerTarget)
        assertEquals(QuranScreen.Bookmarks, fromBookmark.back().screen)
    }

    @Test
    fun goToFromAnotherScreenEntersTheReaderFromHome() {
        val state = QuranNavigationState().openBookmarks().goTo(QuranReference(3, 7))

        assertEquals(QuranScreen.Reader, state.screen)
        assertEquals(QuranScreen.Home, state.back().screen)
    }

    @Test
    fun theQuranTabOpensTheIndexAndBackReturnsHome() {
        val state = QuranNavigationState().selectTab(QuranTab.QuranIndex)

        assertEquals(QuranScreen.QuranIndex, state.screen)
        assertEquals(QuranTab.QuranIndex, state.activeTab)
        assertEquals(QuranScreen.Home, state.back().screen)
    }

    @Test
    fun aSurahOpenedFromTheDedicatedIndexReturnsToTheIndex() {
        val reader = QuranNavigationState()
            .selectTab(QuranTab.QuranIndex)
            .openSurah(18)

        assertEquals(QuranScreen.Reader, reader.screen)
        assertNull("the bottom bar is hidden while reading", reader.activeTab)
        assertEquals(QuranScreen.QuranIndex, reader.back().screen)
    }

    @Test
    fun mushafOpenedFromTheIndexReturnsToTheIndex() {
        val reader = QuranNavigationState()
            .selectTab(QuranTab.QuranIndex)
            .openMushaf(145)

        assertEquals(QuranScreen.Mushaf, reader.screen)
        assertEquals(QuranScreen.QuranIndex, reader.back().screen)
    }

    @Test
    fun theMushafOriginSurvivesSavingAndRestoring() {
        val state = QuranNavigationState()
            .selectTab(QuranTab.QuranIndex)
            .openMushaf(145)

        val scope = object : SaverScope {
            override fun canBeSaved(value: Any): Boolean = true
        }
        val saved = with(QuranNavigationState.Saver) { scope.save(state) }
        val restored = saved?.let { QuranNavigationState.Saver.restore(it) }

        assertEquals(QuranScreen.QuranIndex, restored?.back()?.screen)
        assertEquals(145, restored?.mushafPage)
    }

    @Test
    fun everyTabSelectionMapsToItsScreen() {
        assertEquals(QuranScreen.Home, QuranNavigationState().selectTab(QuranTab.Home).screen)
        assertEquals(
            QuranScreen.QuranIndex,
            QuranNavigationState().selectTab(QuranTab.QuranIndex).screen,
        )
        assertEquals(
            QuranScreen.Bookmarks,
            QuranNavigationState().selectTab(QuranTab.Bookmarks).screen,
        )
    }

    @Test
    fun bookmarkAndIndexReadersStayConsistentAcrossGoToAndSurahSteps() {
        val viaBookmark = QuranNavigationState()
            .openBookmarks()
            .openBookmark(QuranReference(1, 1))
            .goTo(QuranReference(114, 6))
            .readerTo(113)
            .back()

        assertEquals(QuranScreen.Bookmarks, viaBookmark.screen)

        val viaIndex = QuranNavigationState()
            .openSurah(1)
            .goTo(QuranReference(114, 6))
            .readerTo(113)
            .back()

        assertEquals(QuranScreen.Home, viaIndex.screen)
    }
}
