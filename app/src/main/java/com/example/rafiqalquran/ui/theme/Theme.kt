package com.example.rafiqalquran.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
    primary = DeepGreen,
    onPrimary = WarmSand,
    primaryContainer = DeepGreenSoft,
    onPrimaryContainer = DeepGreen,
    secondary = MutedGold,
    onSecondary = DarkInk,
    background = WarmSand,
    onBackground = DarkInk,
    surface = WarmSand,
    onSurface = DarkInk,
    surfaceVariant = WarmSandDeep,
    onSurfaceVariant = InkMuted,
    outline = OutlineSand,
)

private val DarkColors = darkColorScheme(
    primary = DeepGreenSoft,
    onPrimary = DeepGreen,
    primaryContainer = DeepGreenNight,
    onPrimaryContainer = DeepGreenSoft,
    secondary = MutedGoldSoft,
    onSecondary = DarkInk,
    background = NightPaper,
    onBackground = NightInk,
    surface = NightPaper,
    onSurface = NightInk,
    surfaceVariant = NightPaperRaised,
    onSurfaceVariant = NightInkMuted,
    outline = OutlineSand,
)

/**
 * Application theme. Follows the system light/dark setting; dynamic colour is intentionally
 * not used so the brand palette stays recognisable.
 */
@Composable
fun RafiqAlQuranTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = RafiqTypography,
        content = content,
    )
}
