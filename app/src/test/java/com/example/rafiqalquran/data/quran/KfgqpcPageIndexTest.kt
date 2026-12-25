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
            "9be998a984cb350483169a28b4b0826008d16717cf77ffbac110f0fe3e5b0267",
            QuranTestAssets.sha256(KfgqpcEdition.PAGE_INDEX_ASSET_PATH),
        )
    }

    @Test
    fun editionDescriptorPinsTheVerifiedArchives() {
        assertEquals("kfgqpc:1441:hafs", KfgqpcEdition.ID)
        assertEquals(604, KfgqpcEdition.PAGE_COUNT)
        assertEquals(6236, KfgqpcEdition.AYAH_COUNT)
        // Official direct download (matches assets/quran/SOURCE.txt's C2FA8D93).
        assertEquals("1441-mushaf-hafs-ai.zip", KfgqpcEdition.OFFICIAL_ARCHIVE)
        assertEquals(443_825_492L, KfgqpcEdition.OFFICIAL_ARCHIVE_BYTES)
        assertEquals(
            "c2fa8d93a7c4f689b58eb32756e1ae56cd1b7ce4826f63e09723be8b092224fb",
            KfgqpcEdition.OFFICIAL_ARCHIVE_SHA256,
        )
        // quran.ws mirror container of the same 604 pages.
        assertEquals("1441-AI-hafs.zip", KfgqpcEdition.MIRROR_ARCHIVE)
        assertEquals(466_430_736L, KfgqpcEdition.MIRROR_ARCHIVE_BYTES)
        assertEquals(
            "280c5d71ca16aaeeb3a343be1b92c76fa6df71d0671e202c026fde12402d9eef",
            KfgqpcEdition.MIRROR_ARCHIVE_SHA256,
        )
        assertTrue(KfgqpcEdition.PAGE_FILES_IDENTICAL_ACROSS_ARCHIVES)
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
            assertEquals(page, index.pageOf(content, page.firstAyah))
            assertEquals(page, index.pageOf(content, page.lastAyah))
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
        assertEquals(145, index.pageNumberOf(content, QuranReference(6, 131)))
        // Page 591 holds 86:1 through 87:10.
        assertEquals(591, index.pageNumberOf(content, QuranReference(86, 1)))
        assertEquals(591, index.pageNumberOf(content, QuranReference(86, 17)))
        assertEquals(591, index.pageNumberOf(content, QuranReference(87, 1)))
        assertEquals(591, index.pageNumberOf(content, QuranReference(87, 10)))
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
        assertEquals(592, index.pageNumberOf(content, QuranReference(87, 11)))
        assertEquals(592, index.pageNumberOf(content, QuranReference(87, 15)))
    }

    @Test
    fun everySurahOpeningIsAPageStartOrAListedTransition() {
        var pageStartOpenings = 0
        var transitionOpenings = 0
        for (surah in 1..114) {
            val opening = QuranReference(surah, 1)
            val page = index.pageOf(content, opening) ?: error("surah $surah has no page")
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
        assertNull(index.pageOf(content, QuranReference(1, 8)))
        assertNull(index.pageOf(content, QuranReference(115, 1)))
        assertNull(index.pageOf(content, QuranReference(0, 1)))
        assertNull(index.pageNumberOf(content, QuranReference(2, 287)))
    }

    @Test
    fun nonexistentAyahAtSurahEndNeverResolvesToAPage() {
        // Regression: page 591 spans 86:1..87:10, so a naive lexicographic interval test wrongly
        // assigned the nonexistent 86:18 (surah 86 has only 17 ayahs) to page 591.
        assertNull(index.pageOf(content, QuranReference(86, 18)))
        assertNull(index.pageNumberOf(content, QuranReference(86, 18)))
        assertFalse(index.page(591)!!.beginsOnPage(content, QuranReference(86, 18)))
        // Regression: page 604 spans 112:1..114:6, so a naive interval test wrongly assigned the
        // nonexistent 112:5 (Al-Ikhlas has only 4 ayahs) to page 604.
        assertNull(index.pageOf(content, QuranReference(112, 5)))
        assertNull(index.pageNumberOf(content, QuranReference(112, 5)))
        assertFalse(index.page(604)!!.beginsOnPage(content, QuranReference(112, 5)))
    }

    @Test
    fun noAyahPastTheEndOfAnySurahResolvesToAPage() {
        // The invariant behind the two regressions above, checked across all 114 surahs.
        for (surah in content.surahs) {
            val firstInvalid = QuranReference(surah.index, surah.ayahCount + 1)
            assertNull("$firstInvalid must not resolve to a page", index.pageOf(content, firstInvalid))
        }
    }

    @Test
    fun validReferencesOnTransitionPagesStillResolve() {
        // Page 591 = 86:1..87:10, crossing 86->87.
        listOf(
            QuranReference(86, 1), QuranReference(86, 17),
            QuranReference(87, 1), QuranReference(87, 10),
        ).forEach { ref ->
            assertEquals(591, index.pageNumberOf(content, ref))
            assertTrue("$ref must begin on page 591", index.page(591)!!.beginsOnPage(content, ref))
        }
        // Page 604 = 112:1..114:6, crossing 112->113->114.
        listOf(
            QuranReference(112, 1), QuranReference(112, 4),
            QuranReference(113, 1), QuranReference(113, 5),
            QuranReference(114, 1), QuranReference(114, 6),
        ).forEach { ref ->
            assertEquals(604, index.pageNumberOf(content, ref))
            assertTrue("$ref must begin on page 604", index.page(604)!!.beginsOnPage(content, ref))
        }
    }

    @Test
    fun invalidSurahAndAyahValuesReturnNull() {
        assertNull(index.pageOf(content, QuranReference(0, 1)))
        assertNull(index.pageOf(content, QuranReference(115, 1)))
        assertNull(index.pageOf(content, QuranReference(1, 0)))
        assertNull(index.pageOf(content, QuranReference(1, -1)))
        // In range but nonexistent in the corpus:
        assertNull(index.pageOf(content, QuranReference(1, 8)))
        assertNull(index.pageOf(content, QuranReference(2, 287)))
    }

    @Test
    fun corpusAwareLookupAndBeginsOnPageMatchEveryOwnedAyah() {
        var seen = 0
        index.pages.forEach { page ->
            val startOrdinal = content.ordinalOf(page.firstAyah)!!
            val endOrdinal = content.ordinalOf(page.lastAyah)!!
            for (ordinal in startOrdinal..endOrdinal) {
                val reference = content.referenceAt(ordinal)!!
                assertEquals(
                    "$reference should resolve to page ${page.page}",
                    page,
                    index.pageOf(content, reference),
                )
                assertTrue(
                    "$reference should begin on page ${page.page}",
                    page.beginsOnPage(content, reference),
                )
                seen++
            }
        }
        assertEquals(6236, seen)
    }

    @Test
    fun pagesListCannotBeMutatedThroughACast() {
        assertThrows(UnsupportedOperationException::class.java) {
            (index.pages as MutableList<MadinahPage>).clear()
        }
    }

    private fun uniformPages(): List<MadinahPage> = (1..604).map { number ->
        MadinahPage(
            page = number,
            firstAyah = QuranReference(1, 1),
            lastAyah = QuranReference(1, 1),
            ayahCount = 1,
            continuesFromPreviousPage = false,
            surahTransitions = emptyList(),
        )
    }

    @Test
    fun pageIndexRejectsStructurallyInvalidPages() {
        val good = uniformPages()
        // Wrong page count.
        assertThrows(QuranContentException::class.java) { KfgqpcPageIndex(good.dropLast(1)) }
        // Pages out of order (labels swapped).
        val swapped = good.toMutableList().also {
            it[0] = it[0].copy(page = 2)
            it[1] = it[1].copy(page = 1)
        }
        assertThrows(QuranContentException::class.java) { KfgqpcPageIndex(swapped) }
        // Overlapping pages: page 2 starts at or before page 1's last ayah.
        val overlap = good.toMutableList().also {
            it[1] = it[1].copy(firstAyah = QuranReference(1, 1), lastAyah = QuranReference(1, 1))
        }
        assertThrows(QuranContentException::class.java) { KfgqpcPageIndex(overlap) }
        // A "transition" that is not a surah-initial ayah (ayah 1).
        val badTransition = good.toMutableList().also {
            it[5] = it[5].copy(surahTransitions = listOf(QuranReference(2, 2)))
        }
        assertThrows(QuranContentException::class.java) { KfgqpcPageIndex(badTransition) }
    }

    @Test
    fun parserIsFailClosed() {
        val good = QuranTestAssets.text(KfgqpcEdition.PAGE_INDEX_ASSET_PATH)
        // Wrong edition id.
        assertThrows(QuranContentException::class.java) {
            KfgqpcPageIndexParser.parse(good.replace("\"kfgqpc:1441:hafs\"", "\"tanzil:pages\""))
        }
        // Wrong declared page count.
        assertThrows(QuranContentException::class.java) {
            KfgqpcPageIndexParser.parse(good.replace("\"pageCount\": 604", "\"pageCount\": 605"))
        }
        // An invalid surah in a page reference (page 1's first ayah 1:1 -> 115:1).
        assertThrows(QuranContentException::class.java) {
            KfgqpcPageIndexParser.parse(
                good.replace(
                    "   \"first\": [\n    1,\n    1\n   ],",
                    "   \"first\": [\n    115,\n    1\n   ],",
                ),
            )
        }
        // A missing required field on every page (count) must not parse into a partial index.
        assertThrows(QuranContentException::class.java) {
            KfgqpcPageIndexParser.parse(good.replace("\"count\":", "\"missingCount\":"))
        }
        // Malformed and truncated JSON.
        assertThrows(QuranContentException::class.java) {
            KfgqpcPageIndexParser.parse("{ this is not json }")
        }
        assertThrows(QuranContentException::class.java) {
            KfgqpcPageIndexParser.parse(good.substring(0, good.length / 2))
        }
    }
}
