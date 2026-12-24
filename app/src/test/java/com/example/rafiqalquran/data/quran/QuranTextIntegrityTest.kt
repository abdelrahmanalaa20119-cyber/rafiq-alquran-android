package com.example.rafiqalquran.data.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Proves that the text the app serves is the published Uthmani text, byte for byte.
 */
@RunWith(RobolectricTestRunner::class)
class QuranTextIntegrityTest {

    private val content: QuranContent get() = QuranTestAssets.content

    @Test
    fun hasOneHundredFourteenSurahs() {
        assertEquals(114, content.surahCount)
        assertEquals((1..114).toList(), content.surahs.map(SurahInfo::index))
    }

    @Test
    fun hasSixThousandTwoHundredThirtySixAyahs() {
        assertEquals(6236, content.ayahCount)
    }

    @Test
    fun everySurahHasContiguousAyahsStartingAtOne() {
        content.surahs.forEach { surah ->
            val ayahs = content.ayahsOf(surah.index)
            assertEquals("surah ${surah.index} size", surah.ayahCount, ayahs.size)
            assertEquals(
                "surah ${surah.index} numbering",
                (1..surah.ayahCount).toList(),
                ayahs.map(QuranAyah::ayah),
            )
        }
    }

    @Test
    fun surahSizesMatchTheCanonicalTable() {
        assertEquals(CANONICAL_SURAH_AYAH_COUNTS, content.surahs.map(SurahInfo::ayahCount))
    }

    @Test
    fun everyReferenceIsUniqueAndOrdinalsRoundTrip() {
        val references = content.ayahs.map(QuranAyah::reference)
        assertEquals(6236, references.toSet().size)
        assertEquals(6236, references.distinct().size)
        references.forEachIndexed { index, reference ->
            assertEquals(index + 1, content.ordinalOf(reference))
            assertEquals(reference, content.referenceAt(index + 1))
        }
    }

    /**
     * Compares the served text against the raw bytes of the published file, so any normalisation,
     * trimming or reordering introduced in code would fail here.
     */
    @Test
    fun servedTextIsIdenticalToThePublishedFile() {
        val raw = QuranTestAssets.text(AssetQuranAssetSource.TEXT_ASSET_PATH)
        val published = AYA_TEXT.findAll(raw).map { it.groupValues[1] }.toList()
        assertEquals(6236, published.size)
        assertEquals(published, content.ayahs.map(QuranAyah::text))
    }

    @Test
    fun uthmaniMarksArePreservedExactly() {
        val all = content.ayahs.joinToString("") { it.text }
        assertEquals("superscript alef", 9726, all.count { it == '\u0670' })
        assertEquals("tatweel below superscript alef", 6736, all.count { it == '\u0640' })
        assertEquals("dagger alef", 13483, all.count { it == '\u0671' })
        assertEquals("small high meem", 510, all.count { it == '\u06E2' })
        assertEquals("small waw", 1257, all.count { it == '\u06E5' })
        assertEquals("small yeh", 957, all.count { it == '\u06E6' })
        assertEquals("sajdah sign", 15, all.count { it == '\u06E9' })
        assertTrue("pause marks", all.count { it in '\u06D6'..'\u06ED' } > 8000)
    }

    @Test
    fun textIsNotUnicodeNormalised() {
        val normalized = content.ayahs.count { ayah ->
            java.text.Normalizer.isNormalized(ayah.text, java.text.Normalizer.Form.NFC)
        }
        assertEquals(488, normalized)
        assertTrue(normalized < content.ayahCount)
    }

    @Test
    fun knownVersesMatchThePublishedText() {
        assertEquals(
            listOf('\u0628', '\u0650', '\u0633', '\u0652', '\u0645', '\u0650'),
            content.ayah(1, 1)!!.text.take(6).toList(),
        )
        assertEquals(
            listOf('\u0627', '\u0644', '\u0653', '\u0645', '\u0653'),
            content.ayah(2, 1)!!.text.toList(),
        )
        assertEquals(39, content.ayah(1, 1)!!.text.length)
        assertEquals(7, content.ayahsOf(1).size)
        assertEquals(6, content.ayahsOf(114).size)
        assertNotNull(content.ayah(114, 6))
        assertEquals(null, content.ayah(114, 7))
    }

    @Test
    fun sajdahMarksCorrespondToTheMetadataSajdahs() {
        val marks = content.ayahs.filter { '\u06E9' in it.text }.map(QuranAyah::reference)
        assertEquals(15, marks.size)
        assertEquals(content.metadata.sajdahs.map(Sajdah::at), marks)
    }

    @Test
    fun rubElHizbIsNotPartOfThisSource() {
        // The chosen canonical XML is the plain Uthmani text: rub-el-hizb markers are published
        // separately and are deliberately not fabricated here.
        assertFalse(content.ayahs.any { '\u06DE' in it.text })
    }

    @Test
    fun textContainsNoLatinCharacters() {
        assertFalse(content.ayahs.any { ayah -> ayah.text.any { it in 'a'..'z' || it in 'A'..'Z' } })
    }

    private companion object {
        val AYA_TEXT = Regex("""<aya index="\d+" text="([^"]*)"""")
    }
}

private val CANONICAL_SURAH_AYAH_COUNTS = listOf(
    7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98, 135,
    112, 78, 118, 64, 77, 227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85, 54, 53, 89,
    59, 37, 35, 38, 29, 18, 45, 60, 49, 62, 55, 78, 96, 29, 22, 24, 13, 14, 11, 11, 18, 12, 12, 30,
    52, 52, 44, 28, 28, 20, 56, 40, 31, 50, 40, 46, 42, 29, 19, 36, 25, 22, 17, 19, 26, 30, 20, 15,
    21, 11, 8, 8, 19, 5, 8, 8, 11, 11, 8, 3, 9, 5, 4, 7, 3, 6, 3, 5, 4, 5, 6,
)
