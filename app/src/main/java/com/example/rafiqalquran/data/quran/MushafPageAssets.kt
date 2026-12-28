package com.example.rafiqalquran.data.quran

import java.util.Locale

/**
 * Locations of the bundled KFGQPC 1441 Hafs page images and the rules that turn a page number into
 * an asset.
 *
 * The 604 images ship inside the APK from first installation, so reading never touches the network,
 * an external file, or a downloaded pack. Filenames are zero-padded (`001.webp` … `604.webp`) so
 * lexical order equals page order and the pack is validated by name as well as by content.
 */
object MushafPageAssets {

    /** Edition-specific asset folder; never share it with the Tanzil text or the page index. */
    const val DIRECTORY = "mushaf/kfgqpc-1441-hafs"

    const val PAGES_DIRECTORY = "$DIRECTORY/pages"

    const val MANIFEST_ASSET_PATH = "$DIRECTORY/manifest.json"

    /** Container format of the bundled pages. Lossless WebP preserves diacritics and medallions. */
    const val FORMAT = "webp"

    /** Number of printed pages in this edition; kept in sync with [KfgqpcEdition.PAGE_COUNT]. */
    const val PAGE_COUNT = KfgqpcEdition.PAGE_COUNT

    /** The canonical asset filename for [page], e.g. `7` → `007.webp`. */
    fun fileName(page: Int): String {
        require(isValidPage(page)) { "page $page is outside 1..$PAGE_COUNT" }
        return String.format(Locale.ROOT, "%03d.%s", page, FORMAT)
    }

    /** The APK-relative asset path for [page]. */
    fun assetPath(page: Int): String = "$PAGES_DIRECTORY/${fileName(page)}"

    fun isValidPage(page: Int): Boolean = page in 1..PAGE_COUNT

    /** [page] clamped into the printed range, used for restoring a stored position safely. */
    fun coercePage(page: Int): Int = page.coerceIn(1, PAGE_COUNT)

    fun nextPage(page: Int): Int? = if (isValidPage(page) && page < PAGE_COUNT) page + 1 else null

    fun previousPage(page: Int): Int? = if (isValidPage(page) && page > 1) page - 1 else null

    /** Right-to-left spread whose *right* page is [right] (an odd page) and left page is [left]. */
    data class Spread(val left: Int, val right: Int)

    /**
     * The two-page spread that contains [page], or `null` when [page] is read on its own.
     *
     * In a right-to-left binding page 1 is a recto read alone; the spread that follows holds the
     * even page on the left and the odd page on the right ((2,3), (4,5) …). Page 604 has no facing
     * odd page, so it is shown alone rather than paired with a page that does not exist.
     */
    fun spreadContaining(page: Int): Spread? {
        if (!isValidPage(page)) return null
        val left = if (page % 2 == 0) page else page - 1
        val right = left + 1
        if (left < 1 || right > PAGE_COUNT) return null
        return Spread(left = left, right = right)
    }

    /** The spread (or single page) a stored [page] belongs to, clamped into range. */
    fun spreadPageFor(page: Int): Int = coercePage(page)

    /** Number of horizontal screens: one per page, or one per spread in two-page mode. */
    fun screenCount(twoPage: Boolean): Int = if (twoPage) TWO_PAGE_SCREENS.size else PAGE_COUNT

    /** The screen that shows [page]: `page-1` alone, or the index of its spread. */
    fun screenIndexOf(page: Int, twoPage: Boolean): Int {
        val safe = coercePage(page)
        if (!twoPage) return safe - 1
        if (safe == 1) return 0
        if (safe == PAGE_COUNT) return TWO_PAGE_SCREENS.size - 1
        return safe / 2
    }

    /**
     * The pages a horizontal [screen] shows, in right-to-left display order: the right-hand page
     * first, then the left-hand page. Single-page screens return one entry.
     *
     * This is the *visible* set; it is deliberately separate from the user's selected printed page,
     * because two different page numbers share one spread. See [MushafSelection].
     */
    fun pagesOfScreen(screen: Int, twoPage: Boolean): List<Int> =
        if (twoPage) {
            twoPageScreens().getOrElse(screen) { listOf(1) }
        } else {
            listOf(coercePage(screen + 1))
        }

    /**
     * The page a freshly settled screen selects on its own, before the user chooses a page inside
     * the spread: the right-hand page (the first entry of [pagesOfScreen]).
     *
     * Used only when a swipe changes the spread; selecting a page that already belongs to the
     * visible spread never rewrites the selection to this default.
     */
    fun defaultSelectedPageOfScreen(screen: Int, twoPage: Boolean): Int =
        pagesOfScreen(screen, twoPage).first()

    /**
     * The page shown on [screen], i.e. the default selection for that screen.
     *
     * Kept for callers that only need a representative page; use [pagesOfScreen] to show a spread
     * and [MushafSelection] to track the exact selected page.
     */
    fun pageOfScreen(screen: Int, twoPage: Boolean): Int =
        defaultSelectedPageOfScreen(screen, twoPage)

    /**
     * Screens for two-page landscape reading, each in right-to-left display order: the *right-hand*
     * page first, then the left-hand page. In a right-to-left binding page 1 is a recto read alone;
     * the spread that follows shows page 2 on the left and page 3 on the right ((3,2) as displayed),
     * then (5,4), (7,6) … Page 604 has no facing odd page and is shown alone.
     */
    fun twoPageScreens(): List<List<Int>> = TWO_PAGE_SCREENS

    private val TWO_PAGE_SCREENS: List<List<Int>> = buildList {
        add(listOf(1))
        var page = 2
        while (page + 1 <= PAGE_COUNT) {
            add(listOf(page + 1, page))
            page += 2
        }
        if (page <= PAGE_COUNT) add(listOf(page))
    }
}

/**
 * The ayahs printed on one Madinah page, resolved against the loaded corpus.
 *
 * This is a *reading aid*, not a printed coordinate map: it lists the verses the page owns so the
 * reader can offer exact Uthmani text for them. It never claims tap-to-ayah positioning on the
 * image, which the edition does not provide.
 */
object MushafPages {

    /** The ayahs that begin on [page], in canonical order, resolved against [content]. */
    fun ayahsOf(content: QuranContent, page: MadinahPage): List<QuranAyah> {
        val start = content.ordinalOf(page.firstAyah) ?: return emptyList()
        val firstIndex = start - 1
        return (0 until page.ayahCount).mapNotNull { offset ->
            content.ayahs.getOrNull(firstIndex + offset)
        }
    }
}
