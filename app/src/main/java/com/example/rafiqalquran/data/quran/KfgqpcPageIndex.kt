package com.example.rafiqalquran.data.quran

import java.io.InputStream
import org.json.JSONObject

/**
 * The verified page partition of the KFGQPC 1441 Hafs edition: which printed page each ayah
 * begins on, for all 6,236 ayahs across 604 pages.
 *
 * It is a pure function of the generated index asset: no method mutates it, and every lookup is a
 * binary search over [pages]. It answers the printed edition's question only — never use it to
 * address Tanzil's metadata pages, and never use [QuranContent.tanzilMetadataPageOf] to address
 * the 1441 page images.
 *
 * Construction validates the page *structure* (numbering, non-empty spans, well-formed
 * transitions). [validateAgainst] additionally proves that the partition tiles a given
 * [QuranContent] exactly — that is the check the tests and the app run before trusting it.
 */
class KfgqpcPageIndex internal constructor(pages: List<MadinahPage>) {

    val pages: List<MadinahPage> = pages.immutableCopy()

    init {
        if (pages.size != KfgqpcEdition.PAGE_COUNT) {
            throw QuranContentException(
                "the KFGQPC page index has ${pages.size} pages, expected ${KfgqpcEdition.PAGE_COUNT}",
            )
        }
        pages.forEachIndexed { position, page ->
            if (page.page != position + 1) {
                throw QuranContentException(
                    "KFGQPC page ${page.page} appears out of order at position ${position + 1}",
                )
            }
            if (position > 0 && page.firstAyah <= pages[position - 1].lastAyah) {
                throw QuranContentException(
                    "KFGQPC page ${page.page} starts at ${page.firstAyah}, not after " +
                        "page ${pages[position - 1].page} (${pages[position - 1].lastAyah})",
                )
            }
            page.surahTransitions.forEach { transition ->
                if (transition.ayah != 1 || transition <= page.firstAyah || transition > page.lastAyah) {
                    throw QuranContentException(
                        "KFGQPC page ${page.page} has a bad surah transition $transition",
                    )
                }
            }
        }
    }

    val pageCount: Int get() = pages.size

    val firstPage: MadinahPage get() = pages.first()

    val lastPage: MadinahPage get() = pages.last()

    fun page(page: Int): MadinahPage? =
        pages.getOrNull(page - 1)?.takeIf { it.page == page }

    /**
     * The page on which [reference] begins, or null when it is outside the corpus.
     *
     * This is the only lookup callers get, and it is corpus-aware: it first proves [reference]
     * exists in [content] (validating both surah and ayah), then binary-searches for the page whose
     * first ayah is at or before the reference, taking the last such page. Because the pages tile
     * the corpus, that page owns the reference.
     *
     * Lexicographic interval comparisons are *not* enough: page 591 spans 86:1..87:10, so an
     * interval test would wrongly match the nonexistent 86:18 (surah 86 has 17 ayahs), and page
     * 604 would match 112:5 (Al-Ikhlas has 4). Resolving the ordinal first means a reference that
     * does not exist can never be assigned to a page.
     */
    fun pageOf(content: QuranContent, reference: QuranReference): MadinahPage? {
        val ordinal = content.ordinalOf(reference) ?: return null
        var low = 0
        var high = pages.lastIndex
        var found: MadinahPage? = null
        while (low <= high) {
            val mid = (low + high) ushr 1
            val startOrdinal = content.ordinalOf(pages[mid].firstAyah) ?: return null
            if (startOrdinal <= ordinal) {
                found = pages[mid]
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return found
    }

    /** Page number on which [reference] begins, or null when it does not exist in [content]. */
    fun pageNumberOf(content: QuranContent, reference: QuranReference): Int? =
        pageOf(content, reference)?.page

    /** Distinct pages that carry a transition into a new surah after their first ayah. */
    fun pagesWithSurahTransitions(): List<MadinahPage> = pages.filter { it.crossesSurahBoundary }

    /**
     * Proves this partition tiles [content]'s corpus exactly and matches the edition's known
     * boundaries. Throws [QuranContentException] on the first inconsistency; returns normally only
     * when every ayah begins on exactly one page, in order, with no gaps or overlaps.
     */
    fun validateAgainst(content: QuranContent) {
        if (content.ayahCount != KfgqpcEdition.AYAH_COUNT) {
            fail("the corpus has ${content.ayahCount} ayahs, expected ${KfgqpcEdition.AYAH_COUNT}")
        }
        if (pages.size != KfgqpcEdition.PAGE_COUNT) {
            fail("the index has ${pages.size} pages, expected ${KfgqpcEdition.PAGE_COUNT}")
        }
        if (firstPage.firstAyah != QuranReference(1, 1)) {
            fail("the index does not begin at 1:1, it begins at ${firstPage.firstAyah}")
        }
        val corpusEnd = content.referenceAt(content.ayahCount)
            ?: fail("the corpus has no last ayah")
        if (lastPage.lastAyah != corpusEnd) {
            fail("the index does not end at the corpus end $corpusEnd, it ends at ${lastPage.lastAyah}")
        }

        var expectedNextOrdinal = 1
        var covered = 0
        pages.forEach { page ->
            val firstOrdinal = content.ordinalOf(page.firstAyah)
                ?: fail("page ${page.page} begins at a missing verse ${page.firstAyah}")
            val lastOrdinal = content.ordinalOf(page.lastAyah)
                ?: fail("page ${page.page} ends at a missing verse ${page.lastAyah}")
            if (firstOrdinal != expectedNextOrdinal) {
                fail(
                    "page ${page.page} begins at ordinal $firstOrdinal, " +
                        "expected $expectedNextOrdinal (gap or overlap)",
                )
            }
            val derived = lastOrdinal - firstOrdinal + 1
            if (derived != page.ayahCount) {
                fail("page ${page.page} claims ${page.ayahCount} ayahs, spans $derived")
            }
            page.surahTransitions.forEach { transition ->
                if (content.ordinalOf(transition) == null) {
                    fail("page ${page.page} transitions at a missing verse $transition")
                }
            }
            covered += derived
            expectedNextOrdinal = lastOrdinal + 1
        }
        if (covered != KfgqpcEdition.AYAH_COUNT) {
            fail("the index covers $covered ayahs, expected ${KfgqpcEdition.AYAH_COUNT}")
        }
        if (expectedNextOrdinal != KfgqpcEdition.AYAH_COUNT + 1) {
            fail("the index does not reach the corpus end; stopped at ordinal $expectedNextOrdinal")
        }

        // Every surah-initial ayah must be accounted for as a page start (or 1:1). Surahs that
        // begin after their page's first ayah must be listed as transitions.
        var transitionsSeen = 0
        for (surah in 1..QuranCanonical.SURAH_COUNT) {
            val opening = QuranReference(surah, 1)
            val page = pageOf(content, opening)
                ?: fail("surah $surah opening $opening is not on any page")
            val isPageStart = page.firstAyah == opening
            val isTransition = page.surahTransitions.contains(opening)
            if (!isPageStart && !isTransition) {
                fail("$opening begins on page ${page.page} but is neither the page start nor a transition")
            }
            if (isPageStart && isTransition) {
                fail("$opening is both the page start and a listed transition on page ${page.page}")
            }
            if (isTransition) transitionsSeen++
        }
        if (transitionsSeen != pagesWithSurahTransitions().sumOf { it.surahTransitions.size }) {
            fail("surah transitions are inconsistent with the page list")
        }
    }

    private fun fail(message: String): Nothing = throw QuranContentException(message)
}

/**
 * Parses the generated page index asset into a [KfgqpcPageIndex].
 *
 * Parsing is fail-closed: a missing field, a wrong edition id, a wrong page count or a malformed
 * reference throws [QuranContentException] rather than yielding a partial index.
 */
object KfgqpcPageIndexParser {

    fun parse(input: InputStream): KfgqpcPageIndex =
        parse(input.use { it.readBytes().toString(Charsets.UTF_8) })

    fun parse(json: String): KfgqpcPageIndex = try {
        parseOrThrow(json)
    } catch (error: QuranContentException) {
        throw error
    } catch (error: Exception) {
        throw QuranContentException("cannot parse the KFGQPC page index", error)
    }

    private fun parseOrThrow(json: String): KfgqpcPageIndex {
        val root = JSONObject(json)
        val edition = root.optString("edition", "")
        if (edition != KfgqpcEdition.ID) {
            fail("unexpected edition id '$edition', expected '${KfgqpcEdition.ID}'")
        }
        val pageCount = root.optInt("pageCount", -1)
        if (pageCount != KfgqpcEdition.PAGE_COUNT) {
            fail("index declares $pageCount pages, expected ${KfgqpcEdition.PAGE_COUNT}")
        }
        val ayahCount = root.optInt("ayahCount", -1)
        if (ayahCount != KfgqpcEdition.AYAH_COUNT) {
            fail("index declares $ayahCount ayahs, expected ${KfgqpcEdition.AYAH_COUNT}")
        }
        val array = root.optJSONArray("pages") ?: fail("index has no pages array")
        if (array.length() != KfgqpcEdition.PAGE_COUNT) {
            fail("index pages array has ${array.length()} entries, expected ${KfgqpcEdition.PAGE_COUNT}")
        }
        val pages = ArrayList<MadinahPage>(array.length())
        for (i in 0 until array.length()) {
            pages.add(parsePage(array.getJSONObject(i)))
        }
        return KfgqpcPageIndex(pages)
    }

    private fun parsePage(pageJson: JSONObject): MadinahPage {
        val page = pageJson.getInt("page")
        val continues = pageJson.getBoolean("continuesFromPreviousPage")
        val transitionsArray = pageJson.optJSONArray("surahTransitions") ?: fail("page $page has no surahTransitions")
        val transitions = ArrayList<QuranReference>(transitionsArray.length())
        for (i in 0 until transitionsArray.length()) {
            transitions.add(reference(transitionsArray.getJSONArray(i), "page $page transition"))
        }
        return MadinahPage(
            page = page,
            firstAyah = reference(pageJson.getJSONArray("first"), "page $page first"),
            lastAyah = reference(pageJson.getJSONArray("last"), "page $page last"),
            ayahCount = pageJson.getInt("count"),
            continuesFromPreviousPage = continues,
            surahTransitions = transitions,
        )
    }

    private fun reference(array: org.json.JSONArray, what: String): QuranReference {
        if (array.length() != 2) fail("$what is not a [surah, ayah] pair")
        val surah = array.getInt(0)
        val ayah = array.getInt(1)
        if (surah < 1 || surah > QuranCanonical.SURAH_COUNT) fail("$what has an invalid surah $surah")
        if (ayah < 1) fail("$what has an invalid ayah $ayah")
        return QuranReference(surah, ayah)
    }

    private fun fail(message: String): Nothing = throw QuranContentException(message)
}
