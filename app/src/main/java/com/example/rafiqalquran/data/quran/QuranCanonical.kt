package com.example.rafiqalquran.data.quran

/**
 * Corpus-level invariants of the Hafs Quran.
 *
 * These are totals, not layout: page, juz, hizb-quarter, manzil and ruku boundaries always come
 * from the published metadata and are never hardcoded here.
 */
object QuranCanonical {
    const val SURAH_COUNT = 114
    const val AYAH_COUNT = 6236
    const val JUZ_COUNT = 30
    const val HIZB_QUARTER_COUNT = 240
    const val MANZIL_COUNT = 7
    const val RUKU_COUNT = 556
    const val PAGE_COUNT = 604
    const val SAJDAH_COUNT = 15

    /** Surah 1 starts with the Basmala as its first ayah; surah 9 has no Basmala at all. */
    val SURAHS_WITHOUT_SEPARATE_BASMALA = setOf(1, 9)

    /** The Basmala is taken verbatim from this verse rather than being authored by the app. */
    val BASMALA_SOURCE = QuranReference(1, 1)

    /**
     * Stable identity of the bundled edition, stored as the content source of every user record.
     *
     * Changing this value silently orphans saved progress and bookmarks, so it must only change
     * when the bundled text itself changes.
     */
    const val CONTENT_SOURCE_ID = "quran:tanzil:uthmani:v1.1"

    /** Location type of a verse position inside [CONTENT_SOURCE_ID]. */
    const val LOCATION_TYPE_AYAH = "ayah"
}

/** Thrown when the bundled Quran assets are missing, malformed or inconsistent. */
class QuranContentException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
