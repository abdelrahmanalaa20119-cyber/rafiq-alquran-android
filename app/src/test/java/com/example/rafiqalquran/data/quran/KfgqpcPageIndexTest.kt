package com.example.rafiqalquran.data.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Verifies the KFGQPC 1441 Hafs page index: that it is the published artifact, that it tiles the
 * canonical corpus exactly, that it matches the edition's known page boundaries, and that it stays
 * separate from the Tanzil metadata page numbering.
 *
 * The page identities come from an audited per-page mapping of the official artwork (the .ai pages
 * carry no extractable text, so identity cannot be read from them without OCR). Everything here
 * checks that mapping against the corpus and against boundaries confirmed by rendering the
 * official pages; a failure means the index is wrong, not that the expectation should change.
 */
@RunWith(RobolectricTestRunner::class)
class KfgqpcPageIndexTest {

    private val content: QuranContent get() = QuranTestAssets.content

    private val index: KfgqpcPageIndex by lazy {
        KfgqpcPageIndexParser.parse(
            QuranTestAssets.text(KfgqpcEdition.PAGE_INDEX_ASSET_PATH),
        )
    }

    @Test
    fun indexIsThePublishedValidatedArtifact() {
        assertEquals(
            "743d31a835e2d29e1a3a742d4c8eeb056d3474d386b2bc49708006c44cd3e75c",
            QuranTestAssets.sha256(KfgqpcEdition.PAGE_INDEX_ASSET_PATH),
        )
    }

    @Test
    fun editionDescriptorPinsTheVerifiedArchive() {
        assertEquals("kfgqpc:1441:hafs", KfgqpcEdition.ID)
        assertEquals(604, KfgqpcEdition.PAGE_COUNT)
        assertEquals(6236, KfgqpcEdition.AYAH_COUNT)
        assertEquals(466_430_736L, KfgqpcEdition.SOURCE_ARCHIVE_BYTES)
        assertEquals(
            "280c5d71ca16aaeeb3a343be1b92c76fa6df71d0671e202c026fde12402d9eef",
            KfgqpcEdition.SOURCE_ARCHIVE_SHA256,
        )
    }

    @Test
    fun indexHasSixHundredAndFourPagesNumberedInOrder() {
        assertEquals(604, index.pageCount)
        assertEquals((1..604).toList(), index.pages.map(MadinahPage::page))
    }

    @Test
    fun indexTilesTheWholeCorpusExactly() {
        // Throws on any gap, overlap, out-of-range verse or missing surah opening.
        index.validateAgainst(content)

        assertEquals(6236, index.pages.sumOf(MadinahPage::ayahCount))
        assertTrue(index.pages.all { it.ayahCount > 0 })
        assertEquals(QuranReference(1, 1), index.firstPage.firstAyah)
        assertEquals(QuranReference(114, 6), index.lastPage.lastAyah)
    }

    @Test
    fun everyAyahBeginsOnExactlyOnePage() {
        var expectedOrdinal = 1
        index.pages.forEach { page ->
            assertEquals(expectedOrdinal, content.ordinalOf(page.firstAyah))
            val lastOrdinal = content.ordinalOf(page.lastAyah)!!
            assertEquals(lastOrdinal - expectedOrdinal + 1, page.ayahCount)
            assertEquals(page, index.pageOf(page.firstAyah))
            assertEquals(page, index.pageOf(page.lastAyah))
            expectedOrdinal = lastOrdinal + 1
        }
        assertEquals(6237, expectedOrdinal)
    }

    @Test
    fun noAyahIsPrintedOnTwoPagesForThisEdition() {
        // The Madinah mushaf ends every page on an ayah boundary; a continuation would need a flag.
        assertTrue(index.pages.none(MadinahPage::continuesFromPreviousPage))
    }

    @Test
    fun requiredSamplePagesMatchThePrintedEdition() {
        assertEquals(QuranReference(1, 1), index.page(1)!!.firstAyah)
        assertEquals(QuranReference(1, 7), index.page(1)!!.lastAyah)
        assertEquals(7, index.page(1)!!.ayahCount)

        assertEquals(QuranReference(2, 1), index.page(2)!!.firstAyah)
        assertEquals(QuranReference(2, 5), index.page(2)!!.lastAyah)

        assertEquals(QuranReference(2, 6), index.page(3)!!.firstAyah)
        assertEquals(QuranReference(2, 16), index.page(3)!!.lastAyah)

        assertEquals(QuranReference(6, 131), index.page(145)!!.firstAyah)
        assertEquals(QuranReference(6, 137), index.page(145)!!.lastAyah)

        assertEquals(QuranReference(86, 1), index.page(591)!!.firstAyah)
        assertEquals(QuranReference(87, 10), index.page(591)!!.lastAyah)
        assertEquals(27, index.page(591)!!.ayahCount)
        assertEquals(listOf(QuranReference(87, 1)), index.page(591)!!.surahTransitions)

        assertEquals(QuranReference(112, 1), index.page(604)!!.firstAyah)
        assertEquals(QuranReference(114, 6), index.page(604)!!.lastAyah)
        assertEquals(
            listOf(QuranReference(113, 1), QuranReference(114, 1)),
            index.page(604)!!.surahTransitions,
        )
    }

    @Test
    fun knownBoundaryDiscrepanciesAreEncoded() {
        // Page 145 begins at 6:131 in the 1441 edition.
        assertEquals(145, index.pageNumberOf(QuranReference(6, 131)))
        // Page 591 holds 86:1 through 87:10.
        assertEquals(591, index.pageNumberOf(QuranReference(86, 1)))
        assertEquals(591, index.pageNumberOf(QuranReference(86, 17)))
        assertEquals(591, index.pageNumberOf(QuranReference(87, 1)))
        assertEquals(591, index.pageNumberOf(QuranReference(87, 10)))
    }

    @Test
    fun kfgqpcPagesAreNotTheTanzilMetadataPages() {
        // Proof the two systems are separate: the same ayah lands on different "pages".
        val reference = QuranReference(6, 131)
        val tanzil = content.tanzilMetadataPageOf(reference)!!
        assertNotNull(tanzil)
        assertTrue(
            "6:131 should sit on a different Tanzil page than KFGQPC page 145",
            tanzil.index != 145,
        )
        // Both systems place 86:1 on page 591, but the page *content* differs: Tanzil page 591 runs
        // on to 87:15, whereas KFGQPC page 591 ends at 87:10 and 87:11 begins page 592.
        assertEquals(591, content.tanzilMetadataPageOf(QuranReference(87, 11))!!.index)
        assertEquals(591, content.tanzilMetadataPageOf(QuranReference(87, 15))!!.index)
        assertEquals(592, index.pageNumberOf(QuranReference(87, 11)))
        assertEquals(592, index.pageNumberOf(QuranReference(87, 15)))
    }

    @Test
    fun everySurahOpeningIsAPageStartOrAListedTransition() {
        var pageStartOpenings = 0
        var transitionOpenings = 0
        for (surah in 1..114) {
            val opening = QuranReference(surah, 1)
            val page = index.pageOf(opening) ?: error("surah $surah has no page")
            val isStart = page.firstAyah == opening
            val isTransition = page.surahTransitions.contains(opening)
            assertTrue("$opening is neither a page start nor a transition", isStart || isTransition)
            assertFalse("$opening is both a start and a transition", isStart && isTransition)
            if (isStart) pageStartOpenings++ else transitionOpenings++
        }
        assertEquals(114, pageStartOpenings + transitionOpenings)
        assertEquals(index.pages.sumOf { it.surahTransitions.size }, transitionOpenings)
        assertEquals(listOf(QuranReference(87, 1)), index.page(591)!!.surahTransitions)
    }

    @Test
    fun outOfRangeLookupsReturnNull() {
        assertNull(index.page(0))
        assertNull(index.page(605))
        assertNull(index.pageOf(QuranReference(1, 8)))
        assertNull(index.pageOf(QuranReference(115, 1)))
        assertNull(index.pageOf(QuranReference(0, 1)))
        assertNull(index.pageNumberOf(QuranReference(2, 287)))
    }

    @Test
    fun pagesListCannotBeMutatedThroughACast() {
        assertThrows(UnsupportedOperationException::class.java) {
            (index.pages as MutableList<MadinahPage>).clear()
        }
    }

    @Test
    fun parserIsFailClosed() {
        val good = QuranTestAssets.text(KfgqpcEdition.PAGE_INDEX_ASSET_PATH)
        assertThrows(QuranContentException::class.java) {
            KfgqpcPageIndexParser.parse(good.replace("\"kfgqpc:1441:hafs\"", "\"tanzil:pages\""))
        }
        assertThrows(QuranContentException::class.java) {
            KfgqpcPageIndexParser.parse(good.replace("\"pageCount\": 604", "\"pageCount\": 605"))
        }
        assertThrows(QuranContentException::class.java) {
            KfgqpcPageIndexParser.parse("{ this is not json }")
        }
    }
}
