package com.example.rafiqalquran.data.hadith

import java.time.LocalDate

/** One verified narration bundled with the app. */
data class HadithEntry(
    val id: String,
    val text: String,
    val collection: String,
    val reference: String,
    val narrator: String,
) {
    init {
        require(id.isNotBlank())
        require(text.isNotBlank())
        require(collection.isNotBlank())
        require(reference.isNotBlank())
        require(narrator.isNotBlank())
    }
}

/**
 * The read-only daily Hadith catalog.
 *
 * The Arabic wording, narrator and source metadata are immutable bundled content. No translation,
 * explanation or virtue is generated here, and selection is local and deterministic.
 */
object DailyHadithCatalog {

    val entries: List<HadithEntry> = listOf(
        HadithEntry(
            id = "deen-an-nasihah",
            text = "الدين النصيحة. قلنا: لمن؟ قال: لله، ولكتابه، ولرسوله، ولأئمة المسلمين وعامتهم.",
            collection = "صحيح مسلم",
            reference = "55a",
            narrator = "تميم الداري",
        ),
        HadithEntry(
            id = "yassiru-wa-la-tuassiru",
            text = "يسروا ولا تعسروا، وبشروا ولا تنفروا.",
            collection = "صحيح البخاري",
            reference = "69",
            narrator = "أنس بن مالك",
        ),
        HadithEntry(
            id = "la-yumin-ahadukum",
            text = "لا يؤمن أحدكم حتى يحب لأخيه ما يحب لنفسه.",
            collection = "صحيح البخاري",
            reference = "13",
            narrator = "أنس بن مالك",
        ),
        HadithEntry(
            id = "man-la-yarham",
            text = "من لا يرحم لا يرحم.",
            collection = "صحيح البخاري",
            reference = "6013",
            narrator = "جرير بن عبد الله",
        ),
    )

    init {
        require(entries.size == 4) { "The daily Hadith catalog must contain exactly four entries" }
        require(entries.map { it.id }.distinct().size == entries.size) {
            "Hadith entry ids must be unique"
        }
    }

    fun forDate(date: LocalDate): HadithEntry =
        entries[Math.floorMod(date.toEpochDay(), entries.size.toLong()).toInt()]

    fun find(id: String): HadithEntry? = entries.firstOrNull { it.id == id }
}
