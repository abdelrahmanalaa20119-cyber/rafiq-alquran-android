package com.example.rafiqalquran.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.rafiqalquran.data.preferences.ThemeMode
import org.junit.Assert.assertEquals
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
    fun lightThemeUsesTheIvoryAndEmeraldIdentity() {
        assertEquals(WarmSand, RafiqLightColors.background)
        assertEquals(DarkInk, RafiqLightColors.onBackground)
        assertEquals(DeepGreen, RafiqLightColors.primary)
        assertEquals(DeepGreenSoft, RafiqLightColors.primaryContainer)
    }

    @Test
    fun darkThemeKeepsTheWarmInkAndEmeraldHierarchy() {
        assertEquals(NightPaper, RafiqDarkColors.background)
        assertEquals(NightInk, RafiqDarkColors.onBackground)
        assertEquals(DeepGreenSoft, RafiqDarkColors.primary)
        assertEquals(DeepGreenNight, RafiqDarkColors.primaryContainer)
    }

    @Test
    fun amoledUsesTrueBlackSurfaces() {
        assertEquals(Color(0xFF000000), RafiqAmoledColors.background)
        assertEquals(Color(0xFF000000), RafiqAmoledColors.surface)
        assertEquals(AmoledRaised, RafiqAmoledColors.surfaceVariant)
    }

    @Test
    fun amoledIsAStoredAppearanceMode() {
        assertEquals(ThemeMode.AMOLED, ThemeMode.fromStorage("AMOLED"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage("unknown"))
    }
}
