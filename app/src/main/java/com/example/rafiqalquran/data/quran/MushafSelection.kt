package com.example.rafiqalquran.data.quran

/**
 * The user's exact place in the printed Mushaf, independent of how many pages are on screen.
 *
 * A horizontal pager screen can show one page or a right-to-left spread of two pages, so "the
 * screen" and "the selected page" are different things. This type keeps the selected page a real
 * page number in `1..604` even when the facing page is displayed next to it: selecting page 2 in the
 * spread that shows pages 2 and 3 does not silently become page 3.
 *
 * Pure and Compose-free so it can be tested directly.
 */
data class MushafSelection(
    val page: Int,
    val twoPage: Boolean,
) {
    init {
        require(MushafPageAssets.isValidPage(page)) { "selected page $page is outside 1..${MushafPageAssets.PAGE_COUNT}" }
    }

    /** The horizontal pager screen that contains [page]. */
    val screen: Int
        get() = MushafPageAssets.screenIndexOf(page, twoPage)

    /** The pages visible on [screen], in right-to-left display order. */
    val visiblePages: List<Int>
        get() = MushafPageAssets.pagesOfScreen(screen, twoPage)

    val previousPage: Int?
        get() = MushafPageAssets.previousPage(page)

    val nextPage: Int?
        get() = MushafPageAssets.nextPage(page)

    fun isVisible(candidate: Int): Boolean = candidate in visiblePages

    /**
     * Selects [candidate] as the printed page, clamped into range.
     *
     * The pager screen may not change — selecting page 3 while pages 2 and 3 are visible keeps the
     * same screen — but the selection still advances, so the indicator, ayah sheet and saved
     * position all follow the selected page.
     */
    fun select(candidate: Int): MushafSelection = copy(page = MushafPageAssets.coercePage(candidate))

    fun selectPrevious(): MushafSelection? = previousPage?.let(::select)

    fun selectNext(): MushafSelection? = nextPage?.let(::select)

    /**
     * Selects the default page of [screen] after the pager settled there, i.e. after a user swipe.
     *
     * The documented default is the right-hand page of the spread ([MushafPageAssets.
     * defaultSelectedPageOfScreen]); programmatic selections that already put the user on [screen]
     * are not rewritten by this.
     */
    fun onScreenSettled(screen: Int): MushafSelection =
        copy(page = MushafPageAssets.defaultSelectedPageOfScreen(screen, twoPage))

    /**
     * Keeps the same printed page while switching reading layout (orientation or two-page mode).
     *
     * The page, not the screen index, survives the change: page 2 stays selected whether it is shown
     * alone or as the left page of the (3, 2) spread.
     */
    fun withLayout(twoPage: Boolean): MushafSelection = copy(twoPage = twoPage)
}
