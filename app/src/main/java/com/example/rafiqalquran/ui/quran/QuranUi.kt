package com.example.rafiqalquran.ui.quran

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.example.rafiqalquran.data.quran.AssetQuranAssetSource

/**
 * The bundled Amiri Quran face, read straight from the packaged asset.
 *
 * It is not copied into `res/font`, so the licence file and the checksum in `assets/` stay the
 * single source of truth for the font that ships.
 */
@Composable
fun rememberQuranFontFamily(): FontFamily {
    val assets = LocalContext.current.assets
    return remember(assets) {
        FontFamily(Font(path = AssetQuranAssetSource.FONT_ASSET_PATH, assetManager = assets))
    }
}

private const val ARABIC_INDIC_ZERO = '\u0660'

/**
 * Renders [number] with Arabic-Indic digits.
 *
 * Done by hand instead of through a locale-dependent formatter so the output is identical on every
 * device and in tests.
 */
internal fun arabicIndic(number: Int): String = buildString {
    val digits = number.toString()
    digits.forEach { character ->
        if (character in '0'..'9') {
            append(ARABIC_INDIC_ZERO + (character - '0'))
        } else {
            append(character)
        }
    }
}

/**
 * Folds Arabic-Indic (٠-٩) and Persian (۰-۹) digits onto ASCII so a query compares equal to
 * `SurahInfo.index.toString()`.
 *
 * Used for the search query only: displayed names and Quran content are never rewritten.
 */
internal fun normalizeDigits(value: String): String = buildString(value.length) {
    value.forEach { character ->
        append(
            when (character) {
                in '\u0660'..'\u0669' -> '0' + (character - '\u0660')
                in '\u06F0'..'\u06F9' -> '0' + (character - '\u06F0')
                else -> character
            },
        )
    }
}
