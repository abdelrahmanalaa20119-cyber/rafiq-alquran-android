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
}
