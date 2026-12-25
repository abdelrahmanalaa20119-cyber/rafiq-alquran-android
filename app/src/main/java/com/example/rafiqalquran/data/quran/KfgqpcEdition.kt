package com.example.rafiqalquran.data.quran

/**
 * Descriptor of the printed Madinah Mushaf edition this project targets for page images:
 * the King Fahd Glorious Qur'an Printing Complex (KFGQPC) 1441 H edition, Hafs 'an Asim.
 *
 * This is deliberately a separate identity from [QuranCanonical.CONTENT_SOURCE_ID] (the Tanzil
 * text) and from the Tanzil metadata page numbering ([TanzilMetadataPage]). The 1441 edition breaks
 * its 604 pages at different verses than the Tanzil metadata does, so the two page systems must
 * never be mixed. See [KfgqpcPageIndex] for the verified ayah-to-page partition.
 */
object KfgqpcEdition {

    /** Stable id of the edition, independent of any text source. */
    const val ID = "kfgqpc:1441:hafs"

    const val RIWAYAH = "Hafs 'an Asim"

    const val PAGE_COUNT = 604

    const val AYAH_COUNT = 6236

    const val PUBLISHER = "King Fahd Glorious Qur'an Printing Complex (KFGQPC)"

    const val SOURCE_URL = "https://qurancomplex.gov.sa/mushaf-printing"

    /** The official source bundle the 604 pages were rendered from. */
    const val SOURCE_ARCHIVE = "1441-AI-hafs.zip"

    const val SOURCE_ARCHIVE_BYTES = 466_430_736L

    /**
     * SHA-256 of the official archive, verified by downloading and hashing it.
     *
     * Note: `assets/quran/SOURCE.txt` records a different value
     * (`C2FA8D93...`) for the same edition. That value could not be reproduced against the real
     * archive; this one can. See `tools/mushaf/KFGQPC_1441_HAFS.md`.
     */
    const val SOURCE_ARCHIVE_SHA256 =
        "280c5d71ca16aaeeb3a343be1b92c76fa6df71d0671e202c026fde12402d9eef"

    /** Packaged location of the generated, validated page index. */
    const val PAGE_INDEX_ASSET_PATH = "mushaf/kfgqpc-1441-hafs-pages.json"
}

/**
 * One printed page of the KFGQPC 1441 Hafs edition.
 *
 * A page *owns* the ayahs that begin on it. [firstAyah] begins on this page, [lastAyah] is the last
 * ayah placed on it, and [ayahCount] is how many ayahs begin here. For this edition the printed
 * page always ends on an ayah boundary, so [continuesFromPreviousPage] is false on every page; the
 * flag exists so a future edition that splits an ayah across pages is represented, not guessed.
 *
 * [surahTransitions] lists the surah-initial ayahs (ayah 1) that begin *inside* the page, after
 * [firstAyah]. A page such as 591 holds the end of one surah and the start of the next, so it
 * carries a transition.
 */
data class MadinahPage(
    val page: Int,
    val firstAyah: QuranReference,
    val lastAyah: QuranReference,
    val ayahCount: Int,
    val continuesFromPreviousPage: Boolean,
    val surahTransitions: List<QuranReference>,
) {
    init {
        require(page >= 1) { "page must be positive" }
        require(ayahCount > 0) { "page ${page} has no ayahs" }
        require(firstAyah <= lastAyah) { "page ${page} first ayah is after its last ayah" }
    }

    /** Whether [reference] begins on this page. */
    fun beginsOnPage(reference: QuranReference): Boolean =
        reference >= firstAyah && reference <= lastAyah

    /** Whether this page opens a new surah after its first ayah. */
    val crossesSurahBoundary: Boolean get() = surahTransitions.isNotEmpty()
}
