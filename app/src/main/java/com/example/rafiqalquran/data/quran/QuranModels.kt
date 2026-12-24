package com.example.rafiqalquran.data.quran

/**
 * Stable identity of a verse.
 *
 * The canonical text is addressed only by `(surah, ayah)`. A global ordinal exists for
 * performance, but it is derived and is never the primary identity.
 */
data class QuranReference(val surah: Int, val ayah: Int) : Comparable<QuranReference> {

    override fun compareTo(other: QuranReference): Int =
        compareValuesBy(this, other, QuranReference::surah, QuranReference::ayah)
}

/** A canonical verse, exactly as published by Tanzil. */
data class QuranAyah(val surah: Int, val ayah: Int, val text: String) {

    val reference: QuranReference = QuranReference(surah, ayah)
}

enum class RevelationType { MECCAN, MEDINAN }

data class SurahInfo(
    val index: Int,
    val nameArabic: String,
    val nameTransliteration: String,
    val nameEnglish: String,
    val ayahCount: Int,
    val revelationType: RevelationType,
    val revelationOrder: Int,
    val rukuCount: Int,
)

/**
 * A derived span of the mushaf: a page, a juz, a hizb quarter, a manzil or a ruku.
 *
 * [ayahCount] is the number of verses from [start] up to the next span's start, so the spans of one
 * kind always tile the whole text without gaps or overlaps.
 */
data class QuranSpan(val index: Int, val start: QuranReference, val ayahCount: Int)

/**
 * One of the 604 page starts published in the Tanzil metadata.
 *
 * These are Tanzil's Medina-mushaf pages. They are **not** the printed pages of the King Fahd
 * Complex 1441 Hafs edition: comparing rendered 1441 pages with these spans showed 571 pages with
 * the same verse count and 33 that differ, because the edition breaks pages at different verses.
 * A page-image reader for the 1441 edition needs its own verified mapping; this type must never be
 * used to address those images.
 */
typealias TanzilMetadataPage = QuranSpan

typealias QuranSection = QuranSpan

enum class SajdahType { OBLIGATORY, RECOMMENDED }

data class Sajdah(val index: Int, val at: QuranReference, val type: SajdahType)
