package com.example.rafiqalquran.data.quran

/** A printed Mushaf page plus the canonical verse that navigation resolved to reach it. */
data class MushafNavigationTarget(
    val page: Int,
    val reference: QuranReference,
)

/**
 * Resolves the reader's navigation choices to printed Mushaf pages.
 *
 * Every boundary and every verse comes from the canonical corpus ([QuranNavigator]) and every page
 * comes from the verified KFGQPC index ([KfgqpcPageIndex.pageNumberOf]). No surah, juz, hizb or page
 * mapping is duplicated here, and a target that the edition does not contain resolves to null
 * instead of an arbitrary page.
 */
class MushafNavigation(
    private val pageIndex: KfgqpcPageIndex,
    private val content: QuranContent,
) {

    /** The canonical verse navigation used by the Go To interface. */
    val navigator: QuranNavigator = QuranNavigator(content)

    val surahCount: Int get() = navigator.surahCount
    val juzCount: Int get() = navigator.juzCount
    val hizbCount: Int get() = navigator.hizbCount

    fun surahName(surah: Int): String? = navigator.surahName(surah)

    fun ayahCountOf(surah: Int): Int? = navigator.ayahCountOf(surah)

    /** The printed page [page] when it exists in the verified index. */
    fun pageTarget(page: Int): MushafNavigationTarget? =
        pageIndex.page(page)?.let { MushafNavigationTarget(it.page, it.firstAyah) }

    /** The printed page on which [reference] begins, when the edition contains that verse. */
    fun referenceTarget(reference: QuranReference): MushafNavigationTarget? =
        pageIndex.pageNumberOf(content, reference)?.let { page ->
            MushafNavigationTarget(page, reference)
        }

    /** [ayah] must exist inside [surah]; an out-of-range choice never clamps to a different verse. */
    fun surahAyahTarget(surah: Int, ayah: Int): MushafNavigationTarget? {
        val count = navigator.ayahCountOf(surah) ?: return null
        if (ayah !in 1..count) return null
        return referenceTarget(QuranReference(surah, ayah))
    }

    fun juzTarget(juz: Int): MushafNavigationTarget? =
        navigator.firstReferenceOfJuz(juz)?.let(::referenceTarget)

    fun hizbTarget(hizb: Int): MushafNavigationTarget? =
        navigator.firstReferenceOfHizb(hizb)?.let(::referenceTarget)

    /** Surah of [page]'s first verse, used to open the navigation sheet near the current page. */
    fun surahOf(page: Int): Int? = pageIndex.page(page)?.firstAyah?.surah
}
