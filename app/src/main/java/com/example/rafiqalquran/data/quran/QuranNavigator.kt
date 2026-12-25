package com.example.rafiqalquran.data.quran

/**
 * Movement through the mushaf, addressed only by [QuranReference].
 *
 * Every boundary is read from the loaded corpus or its published metadata: surah adjacency from the
 * canonical surah list, juz starts from the 30 published juz spans, quarter starts from the 240
 * published hizb quarters. A hizb is four consecutive quarters by definition, so its start is read
 * from the quarter list as well; nothing here hardcodes a verse number.
 *
 * Lookups return null instead of throwing, so a caller that asks for a span the edition does not
 * have simply gets no navigation rather than a crash.
 */
class QuranNavigator(private val content: QuranContent) {

    private companion object {
        /** A hizb is four quarters by definition; the hizb count itself is derived from metadata. */
        const val QUARTERS_PER_HIZB = 4
    }

    val surahCount: Int get() = content.surahCount

    val juzCount: Int get() = content.metadata.juzs.size

    val quarterCount: Int get() = content.metadata.hizbQuarters.size

    /** 60 for the published metadata; zero when the quarter list does not tile into whole hizbs. */
    val hizbCount: Int
        get() = if (quarterCount % QUARTERS_PER_HIZB == 0) quarterCount / QUARTERS_PER_HIZB else 0

    fun surahName(surah: Int): String? = content.surah(surah)?.nameArabic

    fun surahNameOf(reference: QuranReference): String? = surahName(reference.surah)

    fun ayahCountOf(surah: Int): Int? = content.surah(surah)?.ayahCount

    /** The surah after [surah], or null at the end of the mushaf. */
    fun nextSurah(surah: Int): Int? = content.surah(surah + 1)?.index

    /** The surah before [surah], or null at the start of the mushaf. */
    fun previousSurah(surah: Int): Int? = content.surah(surah - 1)?.index

    fun firstAyahOf(surah: Int): QuranReference? = content.ayahsOf(surah).firstOrNull()?.reference

    /** [ayah] folded into the range of [surah], or null when the surah itself does not exist. */
    fun clampedAyah(surah: Int, ayah: Int): Int? {
        val info = content.surah(surah) ?: return null
        return ayah.coerceIn(1, info.ayahCount)
    }

    /** A verse that the bundled edition actually has, or null. */
    fun reference(surah: Int, ayah: Int): QuranReference? {
        val clamped = clampedAyah(surah, ayah) ?: return null
        return QuranReference(surah, clamped).takeIf { content.ayah(it) != null }
    }

    fun firstReferenceOfJuz(juz: Int): QuranReference? =
        content.metadata.juzs.getOrNull(juz - 1)?.start

    fun firstReferenceOfQuarter(quarter: Int): QuranReference? =
        content.metadata.hizbQuarters.getOrNull(quarter - 1)?.start

    fun firstReferenceOfHizb(hizb: Int): QuranReference? {
        if (hizb < 1 || hizb > hizbCount) return null
        return firstReferenceOfQuarter((hizb - 1) * QUARTERS_PER_HIZB + 1)
    }

    fun juzOf(reference: QuranReference): QuranSection? = content.juzOf(reference)

    fun quarterOf(reference: QuranReference): QuranSection? = content.hizbQuarterOf(reference)

    fun hizbOf(reference: QuranReference): Int? =
        quarterOf(reference)?.let { hizbOfQuarter(it.index) }

    fun hizbOfQuarter(quarter: Int): Int? {
        if (hizbCount == 0) return null
        if (quarter < 1 || quarter > quarterCount) return null
        return (quarter - 1) / QUARTERS_PER_HIZB + 1
    }
}
