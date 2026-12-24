package com.example.rafiqalquran.data.quran

/**
 * Read-only view of the canonical Quran and its structure.
 *
 * There is deliberately no mutator: the canonical text cannot be written, updated or deleted from
 * anywhere in the app. Everything handed out is a read-only [List] or an immutable value class.
 *
 * Instances are created only by [QuranContentLoader], which validates the assets before returning.
 */
class QuranContent internal constructor(
    ayahs: List<QuranAyah>,
    surahs: List<SurahInfo>,
    val metadata: QuranMetadata,
) {

    val ayahs: List<QuranAyah> = ayahs.immutableCopy()

    val surahs: List<SurahInfo> = surahs.immutableCopy()

    private val ordinalByReference: Map<QuranReference, Int>
    private val ayahsBySurah: Map<Int, List<QuranAyah>>

    /** The canonical Basmala, taken verbatim from 1:1; used only for display. */
    val basmalaText: String

    init {
        val ordinals = HashMap<QuranReference, Int>(ayahs.size * 2)
        ayahs.forEachIndexed { index, ayah -> ordinals[ayah.reference] = index + 1 }
        ordinalByReference = ordinals
        ayahsBySurah = ayahs.groupBy(QuranAyah::surah).mapValues { it.value.immutableCopy() }
        basmalaText = ayahs.firstOrNull { it.reference == QuranCanonical.BASMALA_SOURCE }?.text
            ?: throw QuranContentException("the canonical text is missing 1:1, so no Basmala exists")
    }

    val ayahCount: Int get() = ayahs.size

    val surahCount: Int get() = surahs.size

    fun surah(index: Int): SurahInfo? = surahs.getOrNull(index - 1)?.takeIf { it.index == index }

    fun ayah(reference: QuranReference): QuranAyah? =
        ordinalOf(reference)?.let { ayahs[it - 1] }

    fun ayah(surah: Int, ayah: Int): QuranAyah? = ayah(QuranReference(surah, ayah))

    fun ayahsOf(surah: Int): List<QuranAyah> = ayahsBySurah[surah] ?: emptyList()

    /** 1-based position of [reference] in the whole corpus, or null when it does not exist. */
    fun ordinalOf(reference: QuranReference): Int? = ordinalByReference[reference]

    fun referenceAt(ordinal: Int): QuranReference? = ayahs.getOrNull(ordinal - 1)?.reference

    /**
     * The Tanzil metadata page that contains [reference].
     *
     * The name is deliberate: this answers "which page of Tanzil's Medina-mushaf numbering", which
     * is not the same question as "which printed page of the KFGQPC 1441 edition". Using it to pick
     * a page image would drift by a verse on the pages where the two layouts disagree.
     */
    fun tanzilMetadataPageOf(reference: QuranReference): TanzilMetadataPage? =
        spanOf(metadata.pages, reference)

    fun juzOf(reference: QuranReference): QuranSection? = spanOf(metadata.juzs, reference)

    fun hizbQuarterOf(reference: QuranReference): QuranSection? =
        spanOf(metadata.hizbQuarters, reference)

    fun manzilOf(reference: QuranReference): QuranSection? = spanOf(metadata.manzils, reference)

    fun rukuOf(reference: QuranReference): QuranSection? = spanOf(metadata.rukus, reference)

    fun sajdahAt(reference: QuranReference): Sajdah? =
        metadata.sajdahs.firstOrNull { it.at == reference }

    /** Display-only opening of [surah]; never an ayah. */
    fun openingOf(surah: Int): SurahOpening = BasmalaPolicy.openingFor(surah, basmalaText)

    private fun spanOf(spans: List<QuranSpan>, reference: QuranReference): QuranSpan? {
        val ordinal = ordinalOf(reference) ?: return null
        var low = 0
        var high = spans.lastIndex
        var found: QuranSpan? = null
        while (low <= high) {
            val mid = (low + high) / 2
            val start = ordinalOf(spans[mid].start) ?: return null
            if (start <= ordinal) {
                found = spans[mid]
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return found
    }
}
