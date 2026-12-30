package com.example.rafiqalquran.ui.quran

import androidx.compose.runtime.saveable.listSaver
import com.example.rafiqalquran.data.quran.QuranReference

/** The screens of the reading experience, including the Quran index and page-image Mushaf. */
enum class QuranScreen { Home, QuranIndex, Reader, Bookmarks, Mushaf }

/** Internal Home sub-screens; the shell uses its own five [QuranBottomDestination] entries. */
enum class QuranTab { Home, QuranIndex, Bookmarks }

/**
 * Where the reading experience is, and where the reader goes back to.
 *
 * Kept as a plain value class so both navigation paths can be unit-tested without Compose: opening
 * a surah from the index or from "continue reading" returns to the home screen, while opening a
 * bookmark returns to the bookmark list the user came from.
 */
data class QuranNavigationState(
    val screen: QuranScreen = QuranScreen.Home,
    val readerSurah: Int = 1,
    val readerTargetAyah: Int = 0,
    val readerOrigin: QuranScreen = QuranScreen.Home,
    val mushafPage: Int = 1,
    val mushafOrigin: QuranScreen = QuranScreen.Home,
) {

    /** The screen family that keeps the shell visible; null inside a full-screen reader. */
    val activeTab: QuranTab?
        get() = when (screen) {
            QuranScreen.Home -> QuranTab.Home
            QuranScreen.QuranIndex -> QuranTab.QuranIndex
            QuranScreen.Bookmarks -> QuranTab.Bookmarks
            QuranScreen.Reader, QuranScreen.Mushaf -> null
        }

    fun selectTab(tab: QuranTab): QuranNavigationState = copy(
        screen = when (tab) {
            QuranTab.Home -> QuranScreen.Home
            QuranTab.QuranIndex -> QuranScreen.QuranIndex
            QuranTab.Bookmarks -> QuranScreen.Bookmarks
        },
    )

    /** Opens the searchable surah index without creating a second list or reader stack. */
    fun openQuranIndex(): QuranNavigationState = copy(screen = QuranScreen.QuranIndex)

    /** The verse the reader should scroll to, or null when it should open at the top. */
    val readerTarget: QuranReference?
        get() = if (readerTargetAyah > 0) QuranReference(readerSurah, readerTargetAyah) else null

    /**
     * Opens [surah] from the index: no target, and back returns to the tab that opened it.
     *
     * The Home dashboard's start action still returns Home; the dedicated Quran index keeps the
     * user in the index so browsing several surahs does not lose their place.
     */
    fun openSurah(surah: Int): QuranNavigationState = copy(
        screen = QuranScreen.Reader,
        readerSurah = surah,
        readerTargetAyah = 0,
        readerOrigin = if (screen == QuranScreen.QuranIndex) QuranScreen.QuranIndex else QuranScreen.Home,
    )

    /** Opens the saved position from the home screen: back returns home. */
    fun continueReading(reference: QuranReference): QuranNavigationState =
        openAt(reference, QuranScreen.Home)

    /** Opens a saved bookmark: back returns to the bookmark list. */
    fun openBookmark(reference: QuranReference): QuranNavigationState =
        openAt(reference, QuranScreen.Bookmarks)

    fun openBookmarks(): QuranNavigationState = copy(screen = QuranScreen.Bookmarks)

    /**
     * Moves the open reader to the first ayah of [surah].
     *
     * Used by the previous/next surah actions: the reader stays where it is, and back keeps
     * returning to wherever the reader was entered from.
     */
    fun readerTo(surah: Int): QuranNavigationState = copy(
        screen = QuranScreen.Reader,
        readerSurah = surah,
        readerTargetAyah = 0,
    )

    /**
     * Jumps to an exact verse, e.g. from the Go To interface.
     *
     * The back target is preserved when the jump happens inside the reader; a jump from the Mushaf
     * reader returns to the Mushaf, and from any other screen the reader is entered from home,
     * exactly like opening a surah from the index.
     */
    fun goTo(reference: QuranReference): QuranNavigationState = copy(
        screen = QuranScreen.Reader,
        readerSurah = reference.surah,
        readerTargetAyah = reference.ayah,
        readerOrigin = when (screen) {
            QuranScreen.Reader -> readerOrigin
            QuranScreen.Mushaf -> QuranScreen.Mushaf
            else -> QuranScreen.Home
        },
    )

    /** Opens the page-image Mushaf reader at [page]; back returns to the opening tab. */
    fun openMushaf(page: Int = 1): QuranNavigationState = copy(
        screen = QuranScreen.Mushaf,
        mushafPage = page,
        mushafOrigin = when (screen) {
            QuranScreen.QuranIndex -> QuranScreen.QuranIndex
            QuranScreen.Bookmarks -> QuranScreen.Bookmarks
            else -> QuranScreen.Home
        },
    )

    /** Moves the open Mushaf reader to [page] without changing where back goes. */
    fun mushafTo(page: Int): QuranNavigationState = copy(
        screen = QuranScreen.Mushaf,
        mushafPage = page,
    )

    /** System back and the reader's back action share this transition. */
    fun back(): QuranNavigationState = when (screen) {
        QuranScreen.Home -> this
        QuranScreen.QuranIndex -> copy(screen = QuranScreen.Home)
        QuranScreen.Bookmarks -> copy(screen = QuranScreen.Home)
        QuranScreen.Reader -> copy(screen = readerOrigin)
        QuranScreen.Mushaf -> copy(screen = mushafOrigin)
    }

    private fun openAt(
        reference: QuranReference,
        origin: QuranScreen,
    ): QuranNavigationState = copy(
        screen = QuranScreen.Reader,
        readerSurah = reference.surah,
        readerTargetAyah = reference.ayah,
        readerOrigin = origin,
    )

    companion object {

        /** Survives a configuration change without pulling in a navigation dependency. */
        val Saver = listSaver<QuranNavigationState, Any>(
            save = { state ->
                listOf(
                    state.screen.name,
                    state.readerSurah,
                    state.readerTargetAyah,
                    state.readerOrigin.name,
                    state.mushafPage,
                    state.mushafOrigin.name,
                )
            },
            restore = { saved ->
                QuranNavigationState(
                    screen = QuranScreen.valueOf(saved[0] as String),
                    readerSurah = saved[1] as Int,
                    readerTargetAyah = saved[2] as Int,
                    readerOrigin = QuranScreen.valueOf(saved[3] as String),
                    mushafPage = saved.getOrNull(4) as? Int ?: 1,
                    mushafOrigin = (saved.getOrNull(5) as? String)
                        ?.let { runCatching { QuranScreen.valueOf(it) }.getOrNull() }
                        ?: QuranScreen.Home,
                )
            },
        )
    }
}
