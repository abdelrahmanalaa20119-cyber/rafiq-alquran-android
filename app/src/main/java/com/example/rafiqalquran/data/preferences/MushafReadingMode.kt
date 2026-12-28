package com.example.rafiqalquran.data.preferences

/** How the Mushaf reader lays out consecutive printed pages. */
enum class MushafReadingMode {
    /** One page (or spread) at a time, turned horizontally in the right-to-left direction. */
    HORIZONTAL,

    /** Consecutive pages stacked vertically and scrolled continuously. */
    VERTICAL,
    ;

    companion object {
        /** Unknown or missing stored values fall back to [HORIZONTAL] rather than failing the read. */
        fun fromStorage(raw: String?): MushafReadingMode =
            entries.firstOrNull { it.name == raw } ?: HORIZONTAL
    }
}
