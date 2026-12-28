package com.example.rafiqalquran.ui.quran.mushaf

import com.example.rafiqalquran.data.quran.MushafPageAssets
import com.example.rafiqalquran.ui.quran.normalizeDigits

/**
 * Reads a page number typed with ASCII (`145`) or Arabic-Indic/Persian (`١٤٥` / `۱۴۵`) digits.
 *
 * The canonical page number stays an [Int]; this only normalises the text field's input so both
 * keyboards reach the same printed page.
 */
object MushafPageNumber {

    private const val MAX_INPUT_DIGITS = 3

    /** Keeps only digits (any supported script), folded to ASCII and capped at three. */
    fun sanitizeInput(input: String): String =
        normalizeDigits(input)
            .filter { it in '0'..'9' }
            .take(MAX_INPUT_DIGITS)

    /** The page typed in [input], or null when it is empty, non-numeric or outside 1..604. */
    fun parse(input: String): Int? {
        val ascii = normalizeDigits(input).filter { it in '0'..'9' }
        if (ascii.isEmpty()) return null
        val value = ascii.toIntOrNull() ?: return null
        return value.takeIf(MushafPageAssets::isValidPage)
    }
}
