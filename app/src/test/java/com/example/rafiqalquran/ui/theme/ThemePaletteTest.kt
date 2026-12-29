package com.example.rafiqalquran.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.rafiqalquran.data.preferences.ThemeMode
import com.example.rafiqalquran.ui.quran.heroSampleSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The product palette is centralized and AMOLED keeps true-black surfaces. */
class ThemePaletteTest {

    @Test
    fun theBrandPaletteMatchesTheApprovedValues() {
        assertEquals(Color(0xFFF4EBDD), WarmSand)
        assertEquals(Color(0xFF173D32), DeepGreen)
        assertEquals(Color(0xFFB59659), MutedGold)
        assertEquals(Color(0xFF292923), DarkInk)
    }

    @Test
    fun amoledUsesTrueBlackSurfaces() {
        assertEquals(Color(0xFF000000), RafiqAmoledColors.background)
        assertEquals(Color(0xFF000000), RafiqAmoledColors.surface)
    }

    @Test
    fun amoledIsAStoredAppearanceMode() {
        assertEquals(ThemeMode.AMOLED, ThemeMode.fromStorage("AMOLED"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage("unknown"))
    }

    @Test
    fun theHeroDecodeDownsamplesOnlyWhenItWouldStillCoverTheTarget() {
        assertEquals(1, heroSampleSize(width = 1080, targetWidthPx = 1080))
        assertEquals(2, heroSampleSize(width = 1080, targetWidthPx = 400))
        assertEquals(1, heroSampleSize(width = 1080, targetWidthPx = 0))
        assertTrue(heroSampleSize(width = 1080, targetWidthPx = 200) >= 2)
    }
}
