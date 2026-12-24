package com.example.rafiqalquran.data.quran

/**
 * Structural metadata of the mushaf, derived from the published Tanzil metadata (v1.0).
 *
 * Every span starts at a real verse and the spans of each kind tile the text exactly; the loader
 * refuses anything else, so a lookup can never point at a verse that does not exist.
 */
data class QuranMetadata(
    val version: String,
    val copyright: String,
    /**
     * The 604 page boundaries of the Tanzil metadata source, not of a printed mushaf.
     *
     * They are internally consistent (they tile the 6,236 verses) but they do not line up with the
     * King Fahd Complex 1441 Hafs edition on every page, so they must not be used to index that
     * edition's page images. See [TanzilMetadataPage].
     */
    val pages: List<TanzilMetadataPage>,
    val juzs: List<QuranSection>,
    val hizbQuarters: List<QuranSection>,
    val manzils: List<QuranSection>,
    val rukus: List<QuranSection>,
    val sajdahs: List<Sajdah>,
)
