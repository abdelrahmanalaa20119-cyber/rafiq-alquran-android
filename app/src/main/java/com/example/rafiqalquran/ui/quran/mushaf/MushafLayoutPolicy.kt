package com.example.rafiqalquran.ui.quran.mushaf

import com.example.rafiqalquran.data.preferences.MushafReadingMode

/** Pure layout decisions for the reader, testable without a screen. */
object MushafLayoutPolicy {

    /** Below this width a two-page spread would make each page too small to read. */
    const val TWO_PAGE_MIN_WIDTH_DP = 640f

    /**
     * Two pages only in the horizontal, landscape layout on a wide enough screen.
     *
     * Every other case falls back to a single readable page; the page aspect ratio is never changed
     * to fit two pages into a narrow window.
     */
    fun useTwoPage(mode: MushafReadingMode, landscape: Boolean, widthDp: Float): Boolean =
        mode == MushafReadingMode.HORIZONTAL &&
            landscape &&
            widthDp >= TWO_PAGE_MIN_WIDTH_DP
}
