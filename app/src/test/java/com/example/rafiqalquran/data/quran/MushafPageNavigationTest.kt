package com.example.rafiqalquran.data.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Proves every Mushaf navigation choice resolves through canonical data to the printed page that
 * actually carries the target verse, and that an impossible choice resolves to nothing.
 *
 * The expected pages are never hardcoded: the page index itself is asked for the page, then the
 * target ordinal is checked against that page's verified span.
 */
@RunWith(RobolectricTestRunner::class)
class MushafPageNavigationTest {

    private val content: QuranContent get() = QuranTestAssets.content

    private val index: KfgqpcPageIndex by lazy {
        KfgqpcPageIndexParser.parse(
            QuranTestAssets.text(KfgqpcEdition.PAGE_INDEX_ASSET_PATH),
        )
    }

    private val navigation: MushafNavigation by lazy { MushafNavigation(index, content) }

    private fun assertPageCarries(target: MushafNavigationTarget) {
        val page = checkNotNull(index.page(target.page)) { "page ${target.page} exists" }
        val ordinal = checkNotNull(content.ordinalOf(target.reference))
        val first = checkNotNull(content.ordinalOf(page.firstAyah))
        val last = checkNotNull(content.ordinalOf(page.lastAyah))
        assertTrue(
            "${target.reference} (ordinal $ordinal) is outside page ${page.page} ($first..$last)",
            ordinal in first..last,
        )
    }

    @Test
    fun pageTargetsStayInsideTheVerifiedPack() {
        assertEquals(1, navigation.pageTarget(1)?.page)
        assertEquals(604, navigation.pageTarget(604)?.page)
        assertNull(navigation.pageTarget(0))
        assertNull(navigation.pageTarget(605))
        assertEquals(QuranReference(1, 1), navigation.pageTarget(1)?.reference)
        assertEquals(QuranReference(112, 1), navigation.pageTarget(604)?.reference)
    }

    @Test
    fun theFirstAndLastVerseResolveToTheFirstAndLastPrintedPage() {
        assertEquals(1, navigation.referenceTarget(QuranReference(1, 1))?.page)
        assertEquals(604, navigation.referenceTarget(QuranReference(114, 6))?.page)
        assertNull(navigation.referenceTarget(QuranReference(1, 8)))
        assertNull(navigation.referenceTarget(QuranReference(115, 1)))
    }

    @Test
    fun surahAndAyahResolveToThePageThatCarriesTheVerse() {
        val targets = listOf(
            navigation.surahAyahTarget(1, 1),
            navigation.surahAyahTarget(2, 255),
            navigation.surahAyahTarget(18, 1),
            navigation.surahAyahTarget(36, 58),
            navigation.surahAyahTarget(114, 6),
        )

        targets.forEach { target ->
            val resolved = checkNotNull(target)
            assertEquals(
                QuranReference(resolved.reference.surah, resolved.reference.ayah),
                resolved.reference,
            )
            assertPageCarries(resolved)
        }
    }

    @Test
    fun everyJuzStartResolvesToThePageThatCarriesIt() {
        assertEquals(30, navigation.juzCount)
        (1..navigation.juzCount).forEach { juz ->
            val target = checkNotNull(navigation.juzTarget(juz)) { "juz $juz" }
            assertEquals(
                "juz $juz starts where the canonical metadata says",
                navigation.navigator.firstReferenceOfJuz(juz),
                target.reference,
            )
            assertPageCarries(target)
        }
        assertNull(navigation.juzTarget(0))
        assertNull(navigation.juzTarget(31))
    }

    @Test
    fun everyHizbStartResolvesToThePageThatCarriesIt() {
        assertEquals(60, navigation.hizbCount)
        (1..navigation.hizbCount).forEach { hizb ->
            val target = checkNotNull(navigation.hizbTarget(hizb)) { "hizb $hizb" }
            assertEquals(
                "hizb $hizb starts where the canonical metadata says",
                navigation.navigator.firstReferenceOfHizb(hizb),
                target.reference,
            )
            assertPageCarries(target)
        }
        assertNull(navigation.hizbTarget(0))
        assertNull(navigation.hizbTarget(61))
    }

    @Test
    fun anInvalidSurahOrAyahCannotReachAnArbitraryPage() {
        assertNull(navigation.surahAyahTarget(0, 1))
        assertNull(navigation.surahAyahTarget(115, 1))
        assertNull(navigation.surahAyahTarget(1, 0))
        assertNull(navigation.surahAyahTarget(1, 8))
        assertNull(navigation.surahAyahTarget(2, 287))
    }

    @Test
    fun theSheetOpensAtTheSurahOfTheCurrentPage() {
        assertEquals(1, navigation.surahOf(1))
        assertEquals(2, navigation.surahOf(2))
        assertEquals(112, navigation.surahOf(604))
        assertNull(navigation.surahOf(605))
    }
}
