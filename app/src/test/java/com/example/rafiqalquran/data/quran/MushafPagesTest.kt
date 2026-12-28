package com.example.rafiqalquran.data.quran

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The page reader's pure rules: which ayahs a page owns, and how page numbers map to screens (single
 * page and right-to-left spread). These never touch Compose, so they are checked directly.
 */
@RunWith(RobolectricTestRunner::class)
class MushafPagesTest {

    private val content: QuranContent by lazy { QuranTestAssets.content }
    private val index: KfgqpcPageIndex by lazy {
        runBlocking { MushafPageRepository.from(QuranTestAssets.context).pageIndex() }
    }

    @Test
    fun everyAyahBelongsToExactlyOnePageInCanonicalOrder() {
        val seen = HashSet<QuranReference>()
        var total = 0
        for (page in index.pages) {
            val ayahs = MushafPages.ayahsOf(content, page)
            assertEquals("page ${page.page} ayah count", page.ayahCount, ayahs.size)
            assertEquals("page ${page.page} first ayah", page.firstAyah, ayahs.first().reference)
            assertEquals("page ${page.page} last ayah", page.lastAyah, ayahs.last().reference)
            ayahs.forEach { ayah ->
                assertTrue("${ayah.reference} appears on more than one page", seen.add(ayah.reference))
            }
            total += ayahs.size
        }
        assertEquals("all ayahs accounted for", KfgqpcEdition.AYAH_COUNT, total)
        assertEquals("no ayah missing", content.ayahCount, seen.size)
    }

    @Test
    fun pageTransitionListsTheStartingAyahOfTheNextSurah() {
        val page = index.page(591) ?: error("page 591 missing")
        assertTrue("page 591 starts surah 87", page.surahTransitions.contains(QuranReference(87, 1)))
        assertTrue(
            "surah 87:1 is really on page 591",
            MushafPages.ayahsOf(content, page).any { it.reference == QuranReference(87, 1) },
        )
    }

    @Test
    fun singlePageScreenMapsBothWays() {
        assertEquals(604, MushafPageAssets.screenCount(twoPage = false))
        for (page in 1..KfgqpcEdition.PAGE_COUNT) {
            assertEquals(page - 1, MushafPageAssets.screenIndexOf(page, twoPage = false))
            assertEquals(page, MushafPageAssets.pageOfScreen(page - 1, twoPage = false))
        }
    }

    @Test
    fun twoPageSpreadFollowsRightToLeftBinding() {
        val screens = MushafPageAssets.twoPageScreens()

        assertEquals("one recto + 301 spreads + one standalone = 303 screens", 303, screens.size)
        assertEquals(listOf(1), screens.first())
        assertEquals(listOf(KfgqpcEdition.PAGE_COUNT), screens.last())
        assertEquals(303, MushafPageAssets.screenCount(twoPage = true))

        for (index in 1 until screens.size - 1) {
            val spread = screens[index]
            assertEquals("spread $index must hold two pages", 2, spread.size)
            assertEquals("right page must follow the left page", spread[1] + 1, spread[0])
            assertEquals("the right-hand page is odd", 1, spread[0] % 2)
        }

        val all = screens.flatten()
        assertEquals("every page shown exactly once", KfgqpcEdition.PAGE_COUNT, all.size)
        assertEquals((1..KfgqpcEdition.PAGE_COUNT).toSet(), all.toSet())

        for (page in 1..KfgqpcEdition.PAGE_COUNT) {
            val screen = MushafPageAssets.screenIndexOf(page, twoPage = true)
            assertTrue("page $page maps to a screen that contains it", screens[screen].contains(page))
        }
    }

    @Test
    fun screenPagesExposeBothPagesInDisplayOrder() {
        assertEquals(listOf(1), MushafPageAssets.pagesOfScreen(0, twoPage = true))
        assertEquals(listOf(3, 2), MushafPageAssets.pagesOfScreen(1, twoPage = true))
        assertEquals(listOf(5, 4), MushafPageAssets.pagesOfScreen(2, twoPage = true))
        assertEquals(listOf(604), MushafPageAssets.pagesOfScreen(302, twoPage = true))

        assertEquals("a settled spread defaults to its right-hand page", 3, MushafPageAssets.defaultSelectedPageOfScreen(1, twoPage = true))
        assertEquals(5, MushafPageAssets.defaultSelectedPageOfScreen(2, twoPage = true))

        assertEquals(listOf(2), MushafPageAssets.pagesOfScreen(1, twoPage = false))
        assertEquals(2, MushafPageAssets.defaultSelectedPageOfScreen(1, twoPage = false))
    }

    @Test
    fun ayahSheetFollowsTheSelectedPageNotTheSpreadDefault() {
        val selectedLeftPage = MushafSelection(page = 2, twoPage = true)
        val pageTwo = requireNotNull(index.page(selectedLeftPage.page))
        val pageThree = requireNotNull(index.page(3))

        assertEquals("pages 2 and 3 share a spread", selectedLeftPage.screen, MushafSelection(3, true).screen)
        assertNotEquals("but they own different ayahs", pageTwo.firstAyah, pageThree.firstAyah)

        val ayahs = MushafPages.ayahsOf(content, pageTwo)
        assertEquals("the sheet shows page 2's first ayah", pageTwo.firstAyah, ayahs.first().reference)
        assertEquals("and page 2's last ayah", pageTwo.lastAyah, ayahs.last().reference)
        assertEquals(pageTwo.ayahCount, ayahs.size)
    }

    @Test
    fun pageBoundariesAreExact() {
        assertNull(MushafPageAssets.previousPage(1))
        assertNull(MushafPageAssets.nextPage(KfgqpcEdition.PAGE_COUNT))
        assertEquals(2, MushafPageAssets.nextPage(1))
        assertEquals(KfgqpcEdition.PAGE_COUNT - 1, MushafPageAssets.previousPage(KfgqpcEdition.PAGE_COUNT))
        assertEquals(1, MushafPageAssets.coercePage(0))
        assertEquals(KfgqpcEdition.PAGE_COUNT, MushafPageAssets.coercePage(9999))
        assertFalse(MushafPageAssets.isValidPage(0))
        assertFalse(MushafPageAssets.isValidPage(KfgqpcEdition.PAGE_COUNT + 1))
    }

    @Test
    fun assetNamesAreZeroPaddedAndEditionSpecific() {
        assertEquals("001.webp", MushafPageAssets.fileName(1))
        assertEquals("007.webp", MushafPageAssets.fileName(7))
        assertEquals("604.webp", MushafPageAssets.fileName(604))
        assertEquals("mushaf/kfgqpc-1441-hafs/pages/007.webp", MushafPageAssets.assetPath(7))
    }
}
