package com.example.rafiqalquran.data.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two-page regressions: a spread shows two pages, but the selected page stays an exact page
 * number and every selection is observable even when the pager screen does not move.
 */
class MushafSelectionTest {

    @Test
    fun openingPageTwoShowsTheSpreadButKeepsPageTwoSelected() {
        val selection = MushafSelection(page = 2, twoPage = true)

        assertEquals("the (3, 2) spread is screen 1", 1, selection.screen)
        assertEquals("right page first, then left", listOf(3, 2), selection.visiblePages)
        assertEquals("page 2 is still the selected printed page", 2, selection.page)
        assertTrue(selection.isVisible(2))
        assertTrue(selection.isVisible(3))
    }

    @Test
    fun openingPageThreeKeepsPageThreeSelectedInTheSameSpread() {
        val selection = MushafSelection(page = 3, twoPage = true)

        assertEquals(1, selection.screen)
        assertEquals(listOf(3, 2), selection.visiblePages)
        assertEquals(3, selection.page)
        assertEquals(
            "pages 2 and 3 share one screen",
            MushafSelection(2, true).screen,
            selection.screen,
        )
    }

    @Test
    fun selectingTheOtherPageOfTheVisibleSpreadChangesSelectionWithoutMovingTheScreen() {
        val left = MushafSelection(3, true).select(2)

        assertEquals("selected page advanced", 2, left.page)
        assertEquals("pager screen is unchanged", 1, left.screen)
        assertNotEquals("the change is observable", 3, left.page)

        val right = left.select(3)
        assertEquals(3, right.page)
        assertEquals(1, right.screen)
    }

    @Test
    fun selectingPageFourKeepsPageFourSelectedInItsSpread() {
        val selection = MushafSelection(4, true)

        assertEquals(2, selection.screen)
        assertEquals(listOf(5, 4), selection.visiblePages)
        assertEquals(4, selection.page)
        assertTrue(selection.isVisible(4))
        assertTrue(selection.isVisible(5))
    }

    @Test
    fun previousAndNextNeverBecomeNoOpsInsideASpread() {
        val onPageTwo = MushafSelection(2, true)
        val toThree = onPageTwo.selectNext()
        requireNotNull(toThree)
        assertEquals("next selects page 3", 3, toThree.page)
        assertEquals("while the spread stays put", onPageTwo.screen, toThree.screen)

        val backToTwo = toThree.selectPrevious()
        requireNotNull(backToTwo)
        assertEquals(2, backToTwo.page)
        assertEquals(onPageTwo.screen, backToTwo.screen)

        val onPageFour = MushafSelection(4, true)
        val toFive = onPageFour.selectNext()
        requireNotNull(toFive)
        assertEquals(5, toFive.page)
        assertEquals(onPageFour.screen, toFive.screen)

        val toFourAgain = toFive.selectPrevious()
        requireNotNull(toFourAgain)
        assertEquals(4, toFourAgain.page)
        assertEquals(onPageFour.screen, toFourAgain.screen)
    }

    @Test
    fun boundariesStayExactInBothLayouts() {
        assertNull(MushafSelection(1, true).selectPrevious())
        assertNull(MushafSelection(604, true).selectNext())

        val firstLandscape = MushafSelection(1, true)
        assertEquals(0, firstLandscape.screen)
        assertEquals(listOf(1), firstLandscape.visiblePages)

        val lastLandscape = MushafSelection(604, true)
        assertEquals("last page is shown alone", 302, lastLandscape.screen)
        assertEquals(listOf(604), lastLandscape.visiblePages)

        val previousOfLast = lastLandscape.selectPrevious()
        requireNotNull(previousOfLast)
        assertEquals(603, previousOfLast.page)
        assertEquals(listOf(603, 602), previousOfLast.visiblePages)

        assertNull(MushafSelection(1, false).selectPrevious())
        assertNull(MushafSelection(604, false).selectNext())
        assertEquals(0, MushafSelection(1, false).screen)
        assertEquals(603, MushafSelection(604, false).screen)
    }

    @Test
    fun aSwipeSettlesOnTheRightHandPageByDefault() {
        // Swiping from the recto onto the first spread selects the right-hand page, page 3.
        assertEquals(3, MushafSelection(2, true).onScreenSettled(1).page)
        // Swiping onto the next spread selects page 5.
        assertEquals(5, MushafSelection(3, true).onScreenSettled(2).page)
        // Single-page screens select the page they show.
        assertEquals(5, MushafSelection(2, false).onScreenSettled(4).page)
    }

    @Test
    fun changingLayoutKeepsTheSelectedPage() {
        val pageTwoInSpred = MushafSelection(2, true)

        val single = pageTwoInSpred.withLayout(twoPage = false)
        assertEquals(2, single.page)
        assertEquals(1, single.screen)
        assertEquals(listOf(2), single.visiblePages)

        val spreadAgain = single.withLayout(twoPage = true)
        assertEquals(2, spreadAgain.page)
        assertEquals(1, spreadAgain.screen)
        assertEquals(listOf(3, 2), spreadAgain.visiblePages)
    }

    @Test
    fun selectingClampsOutOfRangeValues() {
        assertEquals(604, MushafSelection(1, false).select(9999).page)
        assertEquals(1, MushafSelection(604, false).select(0).page)
    }
}
