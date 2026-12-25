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

    /**
     * Official direct download published by the Complex
     * (`https://qurancomplex.gov.sa/files/downloads/1441-mushaf-hafs-ai.zip`). This is the bundle
     * `assets/quran/SOURCE.txt` already records as `C2FA8D93…`; the official renderer
     * (`tools/mushaf/render_mushaf_pages.sh`) also pins this hash and this archive's folder name.
     */
    const val OFFICIAL_ARCHIVE = "1441-mushaf-hafs-ai.zip"

    const val OFFICIAL_ARCHIVE_BYTES = 443_825_492L

    const val OFFICIAL_ARCHIVE_SHA256 =
        "c2fa8d93a7c4f689b58eb32756e1ae56cd1b7ce4826f63e09723be8b092224fb"

    /** quran.ws / quran-svg mirror container of the same edition (different packaging). */
    const val MIRROR_ARCHIVE = "1441-AI-hafs.zip"

    const val MIRROR_ARCHIVE_BYTES = 466_430_736L

    const val MIRROR_ARCHIVE_SHA256 =
        "280c5d71ca16aaeeb3a343be1b92c76fa6df71d0671e202c026fde12402d9eef"

    /**
     * Verified: the two containers hold the exact same 604 page files (all 604 `.ai` files match
     * by SHA-256), so the archive-level hash difference is packaging, not artwork. See
     * `tools/mushaf/KFGQPC_1441_HAFS.md`.
     */
    const val PAGE_FILES_IDENTICAL_ACROSS_ARCHIVES = true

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

    /**
     * Whether [reference] begins on this page, validated against [content].
     *
     * A reference that does not exist in the corpus is never reported as beginning here, even when
     * it is lexicographically inside [firstAyah]..[lastAyah] — for example 86:18 on a page that
     * spans 86:1..87:10. The comparison uses corpus ordinals so surah-end gaps cannot match.
     */
    fun beginsOnPage(content: QuranContent, reference: QuranReference): Boolean {
        val ordinal = content.ordinalOf(reference) ?: return false
        val start = content.ordinalOf(firstAyah) ?: return false
        val end = content.ordinalOf(lastAyah) ?: return false
        return ordinal in start..end
    }

    /** Whether this page opens a new surah after its first ayah. */
    val crossesSurahBoundary: Boolean get() = surahTransitions.isNotEmpty()
}
