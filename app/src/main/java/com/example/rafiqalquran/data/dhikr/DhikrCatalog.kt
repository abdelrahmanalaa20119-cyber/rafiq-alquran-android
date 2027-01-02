package com.example.rafiqalquran.data.dhikr

import java.time.LocalDate

/** A hadith collection and its exact reference number. */
data class DhikrReference(
    val collection: String,
    val hadithNumber: Int,
) {
    init {
        require(collection.isNotBlank())
        require(hadithNumber > 0)
    }
}

/**
 * One verified, locally bundled remembrance.
 *
 * [targetCount] is populated only when the supplied narration itself states a number. It is not
 * inferred from a collection, a theme, or a desired daily habit.
 *
 * [sourceWordingNote] is reserved for a factual source-specific wording difference, such as the
 * reversed phrase order in Sahih Muslim 2694. It never changes the displayed narration.
 */
data class DhikrEntry(
    val id: String,
    val text: String,
    val references: List<DhikrReference>,
    val narrator: String,
    val targetCount: Int? = null,
    val sourceWordingNote: String? = null,
) {
    init {
        require(id.isNotBlank())
        require(text.isNotBlank())
        require(references.isNotEmpty())
        require(narrator.isNotBlank())
        require(targetCount == null || targetCount > 0)
        require(sourceWordingNote == null || sourceWordingNote.isNotBlank())
    }
}

/**
 * The four verified entries used by the initial Home-only daily remembrance card.
 *
 * The Arabic text, collection names, hadith numbers, narrators and the two stated 100-count
 * targets are fixed here. No virtues, rewards, rulings or additional narrations are generated.
 * The date rotation is a deterministic local presentation aid, not a claim of a prescribed Sunnah.
 */
object DailyDhikrCatalog {

    val entries: List<DhikrEntry> = listOf(
        DhikrEntry(
            id = "subhan-allah-al-azeem",
            text = "سبحان الله العظيم، سبحان الله وبحمده",
            references = listOf(
                DhikrReference(collection = "صحيح البخاري", hadithNumber = 6406),
                DhikrReference(collection = "صحيح مسلم", hadithNumber = 2694),
            ),
            narrator = "أبو هريرة",
            sourceWordingNote = "صحيح مسلم ٢٦٩٤ يورد اللفظين بترتيب معكوس: «سبحان الله وبحمده، سبحان الله العظيم»، أما النص المعروض فيطابق رواية صحيح البخاري ٦٤٠٦.",
        ),
        DhikrEntry(
            id = "subhan-allah-wa-bihamdih",
            text = "سبحان الله وبحمده",
            references = listOf(
                DhikrReference(collection = "صحيح البخاري", hadithNumber = 6405),
            ),
            narrator = "أبو هريرة",
            targetCount = 100,
        ),
        DhikrEntry(
            id = "tahlil",
            text = "لا إله إلا الله وحده لا شريك له، له الملك وله الحمد، وهو على كل شيء قدير",
            references = listOf(
                DhikrReference(collection = "صحيح البخاري", hadithNumber = 3293),
                DhikrReference(collection = "صحيح مسلم", hadithNumber = 2691),
            ),
            narrator = "أبو هريرة",
            targetCount = 100,
        ),
        DhikrEntry(
            id = "hawqala",
            text = "لا حول ولا قوة إلا بالله",
            references = listOf(
                DhikrReference(collection = "صحيح البخاري", hadithNumber = 6384),
                DhikrReference(collection = "صحيح مسلم", hadithNumber = 2704),
            ),
            narrator = "أبو موسى الأشعري",
        ),
    )

    /** Selects the same entry for every call with the same local calendar date. */
    fun forDate(date: LocalDate): DhikrEntry =
        entries[Math.floorMod(date.toEpochDay(), entries.size.toLong()).toInt()]

    fun find(id: String): DhikrEntry? = entries.firstOrNull { it.id == id }
}
