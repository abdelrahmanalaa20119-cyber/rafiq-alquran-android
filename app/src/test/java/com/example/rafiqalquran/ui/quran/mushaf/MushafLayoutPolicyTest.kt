package com.example.rafiqalquran.ui.quran.mushaf

import com.example.rafiqalquran.data.preferences.MushafReadingMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Narrow screens fall back to one page instead of shrinking a spread below readability. */
class MushafLayoutPolicyTest {

    @Test
    fun portraitAlwaysUsesASinglePage() {
        assertFalse(MushafLayoutPolicy.useTwoPage(MushafReadingMode.HORIZONTAL, landscape = false, widthDp = 360f))
        assertFalse(MushafLayoutPolicy.useTwoPage(MushafReadingMode.HORIZONTAL, landscape = false, widthDp = 900f))
    }

    @Test
    fun narrowLandscapeFallsBackToASinglePage() {
        assertFalse(MushafLayoutPolicy.useTwoPage(MushafReadingMode.HORIZONTAL, landscape = true, widthDp = 599f))
        assertFalse(MushafLayoutPolicy.useTwoPage(MushafReadingMode.HORIZONTAL, landscape = true, widthDp = 639f))
        assertFalse(MushafLayoutPolicy.useTwoPage(MushafReadingMode.HORIZONTAL, landscape = true, widthDp = 639.9f))
    }

    @Test
    fun wideLandscapeUsesATwoPageSpread() {
        assertTrue(MushafLayoutPolicy.useTwoPage(MushafReadingMode.HORIZONTAL, landscape = true, widthDp = 640f))
        assertTrue(MushafLayoutPolicy.useTwoPage(MushafReadingMode.HORIZONTAL, landscape = true, widthDp = 840f))
    }

    @Test
    fun verticalModeNeverSplitsIntoSpreads() {
        assertFalse(MushafLayoutPolicy.useTwoPage(MushafReadingMode.VERTICAL, landscape = true, widthDp = 1200f))
    }
}
