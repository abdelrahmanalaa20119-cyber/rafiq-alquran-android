package com.example.rafiqalquran.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = EmeraldGreen,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldOnContainer,
    secondary = DesertGold,
    onSecondary = Color.White,
    background = SandSurface,
    onBackground = InkOnSurface,
    surface = SandSurface,
    onSurface = InkOnSurface,
    surfaceVariant = SandSurfaceVariant,
    onSurfaceVariant = InkOnSurfaceVariant,
)

private val DarkColors = darkColorScheme(
    primary = EmeraldGreenLight,
    onPrimary = EmeraldOnContainer,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = EmeraldOnContainerDark,
    secondary = DesertGoldLight,
    onSecondary = InkOnSurface,
    background = NightSurface,
    onBackground = NightOnSurface,
    surface = NightSurface,
    onSurface = NightOnSurface,
    surfaceVariant = InkOnSurfaceVariant,
    onSurfaceVariant = NightOnSurfaceVariant,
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
