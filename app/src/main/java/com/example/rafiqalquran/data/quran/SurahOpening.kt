package com.example.rafiqalquran.data.quran

/**
 * What is shown before a surah's first ayah.
 *
 * [Basmala] is display-only: it is never stored as a verse, never carries an ayah number and is not
 * part of the canonical 6,236 verses. It exists so the reader can render the opening without
 * editing, duplicating or renumbering the canonical text.
 */
sealed interface SurahOpening {

    /** Display-only Basmala, using the exact canonical 1:1 text. */
    data class Basmala(val text: String) : SurahOpening

    /** Nothing is shown: surah 1 already starts with the Basmala, and surah 9 has none. */
    data object None : SurahOpening
}

object BasmalaPolicy {

    /**
     * Surah 1 has no separate Basmala because 1:1 *is* the Basmala; surah 9 has none at all; every
     * other surah is opened with a display-only Basmala.
     */
    fun openingFor(surah: Int, basmalaText: String): SurahOpening {
        require(surah in 1..114) { "surah out of range: $surah" }
        return if (surah == 1 || surah == 9) SurahOpening.None else SurahOpening.Basmala(basmalaText)
    }
}
