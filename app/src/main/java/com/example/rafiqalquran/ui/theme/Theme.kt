package com.example.rafiqalquran.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

internal val RafiqLightColors = lightColorScheme(
    primary = DeepGreen,
    onPrimary = WarmSand,
    primaryContainer = DeepGreenSoft,
    onPrimaryContainer = DeepGreen,
    secondary = MutedGold,
    onSecondary = DarkInk,
    // Readable gold for text and icons; secondary stays decorative (2.38:1 would fail AA).
    tertiary = GoldInk,
    onTertiary = WarmSand,
    background = WarmSand,
    onBackground = DarkInk,
    surface = WarmSand,
    onSurface = DarkInk,
    surfaceVariant = WarmSandDeep,
    onSurfaceVariant = InkMuted,
    outline = OutlineSand,
)

internal val RafiqDarkColors = darkColorScheme(
    primary = DeepGreenSoft,
    onPrimary = DeepGreen,
    primaryContainer = DeepGreenNight,
    onPrimaryContainer = DeepGreenSoft,
    secondary = MutedGoldSoft,
    onSecondary = DarkInk,
    tertiary = MutedGoldSoft,
    onTertiary = DarkInk,
    background = NightPaper,
    onBackground = NightInk,
    surface = NightPaper,
    onSurface = NightInk,
    surfaceVariant = NightPaperRaised,
    onSurfaceVariant = NightInkMuted,
    outline = OutlineSand,
)

/** True-black surfaces for OLED panels, with the same warm ink and restrained gold. */
internal val RafiqAmoledColors = darkColorScheme(
    primary = DeepGreenSoft,
    onPrimary = DeepGreen,
    primaryContainer = DeepGreenNight,
    onPrimaryContainer = DeepGreenSoft,
    secondary = MutedGoldSoft,
    onSecondary = DarkInk,
    tertiary = MutedGoldSoft,
    onTertiary = DarkInk,
    background = AmoledBlack,
    onBackground = NightInk,
    surface = AmoledBlack,
    onSurface = NightInk,
    surfaceVariant = AmoledRaised,
    onSurfaceVariant = NightInkMuted,
    outline = OutlineSand,
)

/**
 * Application theme. Follows the persisted appearance when supplied; dynamic colour is
 * intentionally not used so the brand palette stays recognisable.
 */
@Composable
fun RafiqAlQuranTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    amoled: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = when {
        amoled -> RafiqAmoledColors
        darkTheme -> RafiqDarkColors
        else -> RafiqLightColors
    }
    MaterialTheme(
        colorScheme = colors,
        typography = RafiqTypography,
        shapes = RafiqShapes,
        content = content,
    )
}
