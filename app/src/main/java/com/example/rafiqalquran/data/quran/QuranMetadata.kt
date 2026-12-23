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
    val pages: List<QuranPage>,
    val juzs: List<QuranSection>,
    val hizbQuarters: List<QuranSection>,
    val manzils: List<QuranSection>,
    val rukus: List<QuranSection>,
    val sajdahs: List<Sajdah>,
)
