package com.example.rafiqalquran.data.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Checks the published structural metadata and the spans derived from it.
 *
 * The spans must tile the corpus exactly: every verse belongs to exactly one page, juz, hizb
 * quarter, manzil and ruku, and no span may be empty or point at a verse that does not exist.
 */
@RunWith(RobolectricTestRunner::class)
class QuranMetadataIntegrityTest {

    private val content: QuranContent get() = QuranTestAssets.content
    private val metadata: QuranMetadata get() = content.metadata

    @Test
    fun metadataIsThePublishedVersion10() {
        assertEquals("1.0", metadata.version)
        assertTrue(metadata.copyright.contains("Tanzil.info"))
    }

    @Test
    fun corpusTotalsAreCorrect() {
        assertEquals(30, metadata.juzs.size)
        assertEquals(240, metadata.hizbQuarters.size)
        assertEquals(7, metadata.manzils.size)
        assertEquals(556, metadata.rukus.size)
        assertEquals(604, metadata.pages.size)
        assertEquals(15, metadata.sajdahs.size)
    }

    @Test
    fun spansAreNumberedInOrder() {
        listOf(
            "pages" to metadata.pages,
            "juzs" to metadata.juzs,
            "hizb quarters" to metadata.hizbQuarters,
            "manzils" to metadata.manzils,
            "rukus" to metadata.rukus,
        ).forEach { (name, spans) ->
            assertEquals(name, (1..spans.size).toList(), spans.map(QuranSpan::index))
        }
        assertEquals((1..15).toList(), metadata.sajdahs.map(Sajdah::index))
    }

    @Test
    fun everySpanStartsAtAnExistingVerseAndIncreasesStrictly() {
        listOf(
            "pages" to metadata.pages,
            "juzs" to metadata.juzs,
            "hizb quarters" to metadata.hizbQuarters,
            "manzils" to metadata.manzils,
            "rukus" to metadata.rukus,
        ).forEach { (name, spans) ->
            val ordinals = spans.map { span ->
                content.ordinalOf(span.start)
                    ?: error("$name ${span.index} starts at a missing verse ${span.start}")
            }
            assertEquals("$name must start at 1:1", QuranReference(1, 1), spans.first().start)
            assertTrue("$name starts must increase", ordinals.zipWithNext().all { it.first < it.second })
        }
    }

    @Test
    fun pageSpansCoverAllSixThousandTwoHundredThirtySixAyahs() {
        val pages = metadata.pages
        assertEquals(6236, pages.sumOf(QuranSpan::ayahCount))
        assertTrue(pages.all { it.ayahCount > 0 })
        assertEquals(QuranReference(1, 1), pages.first().start)
        val last = pages.last()
        assertEquals(QuranReference(114, 6), content.referenceAt(6236))
        assertEquals(6236, content.ordinalOf(last.start)!! + last.ayahCount - 1)
    }

    @Test
    fun eachKindOfSpanTilesTheWholeCorpus() {
        listOf(
            "pages" to metadata.pages,
            "juzs" to metadata.juzs,
            "hizb quarters" to metadata.hizbQuarters,
            "manzils" to metadata.manzils,
            "rukus" to metadata.rukus,
        ).forEach { (name, spans) ->
            assertEquals(name, 6236, spans.sumOf(QuranSpan::ayahCount))
        }
    }

    @Test
    fun everyAyahBelongsToExactlyOnePageJuzQuarterManzilAndRuku() {
        var previousPage = 0
        var previousJuz = 0
        var previousQuarter = 0
        var previousManzil = 0
        var previousRuku = 0
        content.ayahs.forEach { ayah ->
            val page = content.tanzilMetadataPageOf(ayah.reference) ?: error("${ayah.reference} has no page")
            val juz = content.juzOf(ayah.reference) ?: error("${ayah.reference} has no juz")
            val quarter = content.hizbQuarterOf(ayah.reference) ?: error("${ayah.reference} has no quarter")
            val manzil = content.manzilOf(ayah.reference) ?: error("${ayah.reference} has no manzil")
            val ruku = content.rukuOf(ayah.reference) ?: error("${ayah.reference} has no ruku")
            assertTrue("page order at ${ayah.reference}", page.index >= previousPage)
            assertTrue("juz order at ${ayah.reference}", juz.index >= previousJuz)
            assertTrue("quarter order at ${ayah.reference}", quarter.index >= previousQuarter)
            assertTrue("manzil order at ${ayah.reference}", manzil.index >= previousManzil)
            assertTrue("ruku order at ${ayah.reference}", ruku.index >= previousRuku)
            previousPage = page.index
            previousJuz = juz.index
            previousQuarter = quarter.index
            previousManzil = manzil.index
            previousRuku = ruku.index
        }
    }

    @Test
    fun spanBoundariesAgreeWithTheirStarts() {
        listOf(metadata.pages, metadata.juzs, metadata.hizbQuarters, metadata.manzils, metadata.rukus)
            .forEach { spans ->
                spans.forEach { span ->
                    val startOrdinal = content.ordinalOf(span.start)!!
                    val lastOrdinal = startOrdinal + span.ayahCount - 1
                    val endReference = content.referenceAt(lastOrdinal)!!
                    assertEquals(span.index, spanIndexOf(spans, span.start))
                    assertEquals(
                        "span ${span.index} must own its last verse",
                        span.index,
                        spanIndexOf(spans, endReference),
                    )
                }
            }
    }

    @Test
    fun knownPageJuzAndSajdahBoundariesAreCorrect() {
        assertEquals(1, content.tanzilMetadataPageOf(QuranReference(1, 1))?.index)
        assertEquals(2, content.tanzilMetadataPageOf(QuranReference(2, 1))?.index)
        assertEquals(604, content.tanzilMetadataPageOf(QuranReference(114, 6))?.index)
        assertEquals(QuranReference(112, 1), metadata.pages.last().start)

        assertEquals(1, content.juzOf(QuranReference(1, 1))?.index)
        assertEquals(30, content.juzOf(QuranReference(114, 6))?.index)
        assertEquals(1, content.hizbQuarterOf(QuranReference(1, 1))?.index)
        assertEquals(240, content.hizbQuarterOf(QuranReference(114, 6))?.index)

        val obligatory = metadata.sajdahs.filter { it.type == SajdahType.OBLIGATORY }.map(Sajdah::at)
        assertEquals(
            listOf(
                QuranReference(32, 15),
                QuranReference(41, 38),
                QuranReference(53, 62),
                QuranReference(96, 19),
            ),
            obligatory,
        )
        assertEquals(11, metadata.sajdahs.count { it.type == SajdahType.RECOMMENDED })
        assertEquals(SajdahType.RECOMMENDED, content.sajdahAt(QuranReference(7, 206))?.type)
        assertNull(content.sajdahAt(QuranReference(7, 205)))
    }

    @Test
    fun outOfRangeLookupsReturnNull() {
        assertNull(content.tanzilMetadataPageOf(QuranReference(115, 1)))
        assertNull(content.tanzilMetadataPageOf(QuranReference(1, 8)))
        assertNull(content.juzOf(QuranReference(0, 1)))
        assertNull(content.ordinalOf(QuranReference(2, 287)))
        assertNull(content.referenceAt(0))
        assertNull(content.referenceAt(6237))
    }

    @Test
    fun surahMetadataIsComplete() {
        val first = content.surah(1)
        assertNotNull(first)
        assertEquals("الفاتحة", first!!.nameArabic)
        assertEquals("Al-Faatiha", first.nameTransliteration)
        assertEquals("The Opening", first.nameEnglish)
        assertEquals(RevelationType.MECCAN, first.revelationType)
        assertEquals(5, first.revelationOrder)
        assertEquals(286, content.surah(2)!!.ayahCount)
        assertEquals(RevelationType.MEDINAN, content.surah(2)!!.revelationType)
        assertEquals(556, content.surahs.sumOf(SurahInfo::rukuCount))
        assertNull(content.surah(0))
        assertNull(content.surah(115))
    }

    private fun spanIndexOf(spans: List<QuranSpan>, reference: QuranReference): Int {
        val ordinal = content.ordinalOf(reference)!!
        return spans.last { content.ordinalOf(it.start)!! <= ordinal }.index
    }
}
