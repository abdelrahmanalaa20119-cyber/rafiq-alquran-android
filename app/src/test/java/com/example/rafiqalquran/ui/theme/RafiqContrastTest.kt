package com.example.rafiqalquran.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WCAG 2.1 contrast for the colour pairs the Quran screens actually draw.
 *
 * Measured from the shipped [androidx.compose.material3.ColorScheme] values rather than from a design
 * file, so a future palette change fails here instead of shipping unreadable gold on sand.
 */
class RafiqContrastTest {

    /** Relative luminance as defined by WCAG 2.1. */
    private fun luminance(color: Color): Double {
        fun channel(value: Float): Double {
            val c = value.toDouble()
            return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }

    private fun contrast(foreground: Color, background: Color): Double {
        val first = luminance(foreground)
        val second = luminance(background)
        val lighter = maxOf(first, second)
        val darker = minOf(first, second)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun assertAtLeast(ratio: Double, required: Double, what: String) {
        assertTrue(
            "$what is %.2f:1, below the required %.1f:1".format(ratio, required),
            ratio >= required,
        )
    }

    // --- Light theme: gold on the sand surfaces ---------------------------------------------

    @Test
    fun surahIndexNumberMeetsAaLight() {
        // labelLarge, 14sp: normal-sized text.
        assertAtLeast(
            contrast(RafiqLightColors.tertiary, RafiqLightColors.surface),
            4.5,
            "surah index number (tertiary on surface)",
        )
    }

    @Test
    fun ayahNumberLabelMeetsAaLight() {
        // labelMedium on the sand-deep badge.
        assertAtLeast(
            contrast(RafiqLightColors.tertiary, RafiqLightColors.surfaceVariant),
            4.5,
            "ayah number label (tertiary on surfaceVariant)",
        )
    }

    @Test
    fun basmalaMeetsLargeTextAaLight() {
        // 26sp regular counts as large text, so 3:1 applies; it clears 4.5:1 anyway.
        assertAtLeast(
            contrast(RafiqLightColors.tertiary, RafiqLightColors.surface),
            3.0,
            "Basmala (tertiary on surface)",
        )
        assertAtLeast(
            contrast(RafiqLightColors.tertiary, RafiqLightColors.surface),
            4.5,
            "Basmala still clears the normal-text threshold",
        )
    }

    @Test
    fun bookmarkedAyahIconMeetsNonTextContrastLight() {
        // WCAG 1.4.11 requires 3:1 for meaningful icons.
        assertAtLeast(
            contrast(RafiqLightColors.tertiary, RafiqLightColors.surface),
            3.0,
            "bookmarked ayah icon (tertiary on surface)",
        )
    }

    @Test
    fun quranTextMeetsAaaLight() {
        // 27sp reading text; 7:1 is the AAA target for normal text.
        assertAtLeast(
            contrast(RafiqLightColors.onSurface, RafiqLightColors.surface),
            7.0,
            "ayah text (onSurface on surface)",
        )
    }

    @Test
    fun secondaryGoldIsDecorativeOnly() {
        // Documented, not accidental: the raw brand gold is too weak for text, which is exactly why
        // the reader uses tertiary for every gold glyph.
        val onSand = contrast(MutedGold, WarmSand)
        assertTrue(
            "MutedGold is expected to stay below 4.5:1 on sand (decorative only); measured %.2f"
                .format(onSand),
            onSand < 4.5,
        )
    }

    // --- Dark theme -------------------------------------------------------------------------

    @Test
    fun goldMeetsAaLightInDarkTheme() {
        assertAtLeast(
            contrast(RafiqDarkColors.tertiary, RafiqDarkColors.surface),
            4.5,
            "gold on night surface",
        )
        assertAtLeast(
            contrast(RafiqDarkColors.tertiary, RafiqDarkColors.surfaceVariant),
            4.5,
            "gold on night raised surface",
        )
    }

    @Test
    fun quranTextMeetsAaaInDarkTheme() {
        assertAtLeast(
            contrast(RafiqDarkColors.onSurface, RafiqDarkColors.surface),
            7.0,
            "ayah text (onSurface on surface, dark)",
        )
    }

    @Test
    fun primaryTextMeetsAaLightInBothThemes() {
        assertAtLeast(
            contrast(RafiqLightColors.primary, RafiqLightColors.surface),
            4.5,
            "surah title (primary on surface, light)",
        )
        assertAtLeast(
            contrast(RafiqDarkColors.primary, RafiqDarkColors.surface),
            4.5,
            "surah title (primary on surface, dark)",
        )
    }
}
