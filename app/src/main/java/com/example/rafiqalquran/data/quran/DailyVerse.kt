package com.example.rafiqalquran.data.quran

import java.time.LocalDate

/** A verified verse selected for one local calendar day. */
data class DailyVerse(
    val reference: QuranReference,
    val surahNameArabic: String,
    val text: String,
)

/**
 * Deterministic daily selection over the already-validated bundled corpus.
 *
 * The selected text is copied verbatim from [QuranContent]; no normalization, translation or
 * commentary is applied. The same local date always selects the same ordinal for a given corpus.
 */
object DailyVerseSelector {

    fun forDate(content: QuranContent, date: LocalDate): DailyVerse? {
        if (content.ayahCount == 0) return null
        val index = Math.floorMod(date.toEpochDay(), content.ayahCount.toLong()).toInt()
        val ayah = content.ayahs.getOrNull(index) ?: return null
        val surah = content.surah(ayah.surah) ?: return null
        return DailyVerse(
            reference = ayah.reference,
            surahNameArabic = surah.nameArabic,
            text = ayah.text,
        )
    }
}
