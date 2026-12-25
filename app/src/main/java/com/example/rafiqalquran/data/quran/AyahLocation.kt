package com.example.rafiqalquran.data.quran

/**
 * Stable text encoding of a verse position, stored as `locationId` in the user-data tables.
 *
 * The storage layer treats the value as opaque, so everything that reads it must validate it
 * against the loaded corpus before navigating: a saved position can outlive the edition it was
 * written for, and a stored record is never rewritten just because it cannot be used.
 */
object AyahLocation {

    /** Encodes [reference] as `surah:ayah`, e.g. `2:255`. */
    fun encode(reference: QuranReference): String = "${reference.surah}:${reference.ayah}"

    /**
     * Parses `surah:ayah`, returning null for anything that is not a well-formed pair.
     *
     * Only the shape and the surah range are checked here; whether the verse exists is decided by
     * [resolve], which needs the corpus.
     */
    fun decode(locationId: String?): QuranReference? {
        val parts = locationId?.split(':') ?: return null
        if (parts.size != 2) return null
        val surah = parts[0].toIntOrNull() ?: return null
        val ayah = parts[1].toIntOrNull() ?: return null
        if (surah !in 1..QuranCanonical.SURAH_COUNT) return null
        if (ayah < 1) return null
        return QuranReference(surah, ayah)
    }

    /**
     * Decodes [locationId] and confirms that the verse exists in [content].
     *
     * Returns null for a malformed value or a verse that the bundled edition does not have, so a
     * caller can fall back safely without deleting the record it came from.
     */
    fun resolve(content: QuranContent, locationId: String?): QuranReference? =
        decode(locationId)?.takeIf { content.ayah(it) != null }
}
