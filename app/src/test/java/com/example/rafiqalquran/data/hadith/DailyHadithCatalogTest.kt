package com.example.rafiqalquran.data.hadith

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DailyHadithCatalogTest {

    private val expected = listOf(
        ExpectedHadith(
            id = "deen-an-nasihah",
            text = "الدين النصيحة. قلنا: لمن؟ قال: لله، ولكتابه، ولرسوله، ولأئمة المسلمين وعامتهم.",
            collection = "صحيح مسلم",
            reference = "55a",
            narrator = "تميم الداري",
        ),
        ExpectedHadith(
            id = "yassiru-wa-la-tuassiru",
            text = "يسروا ولا تعسروا، وبشروا ولا تنفروا.",
            collection = "صحيح البخاري",
            reference = "69",
            narrator = "أنس بن مالك",
        ),
        ExpectedHadith(
            id = "la-yumin-ahadukum",
            text = "لا يؤمن أحدكم حتى يحب لأخيه ما يحب لنفسه.",
            collection = "صحيح البخاري",
            reference = "13",
            narrator = "أنس بن مالك",
        ),
        ExpectedHadith(
            id = "man-la-yarham",
            text = "من لا يرحم لا يرحم.",
            collection = "صحيح البخاري",
            reference = "6013",
            narrator = "جرير بن عبد الله",
        ),
    )

    @Test
    fun catalogContainsExactlyFourEntries() {
        assertEquals(4, DailyHadithCatalog.entries.size)
    }

    @Test
    fun arabicTextNarratorCollectionAndReferenceArePinnedExactly() {
        assertEquals(expected.size, DailyHadithCatalog.entries.size)
        expected.indices.forEach { index ->
            val entry = DailyHadithCatalog.entries[index]
            val pinned = expected[index]
            assertEquals(pinned.id, entry.id)
            assertEquals(pinned.text, entry.text)
            assertEquals(pinned.collection, entry.collection)
            assertEquals(pinned.reference, entry.reference)
            assertEquals(pinned.narrator, entry.narrator)
        }
    }

    @Test
    fun entryIdsAreUniqueAndUnknownIdsAreRejected() {
        val ids = DailyHadithCatalog.entries.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        assertEquals(expected.map { it.id }.toSet(), ids.toSet())
        assertNull(DailyHadithCatalog.find("not-a-real-hadith"))
    }

    @Test
    fun everyPinnedEntryIsFindableById() {
        expected.forEach { pinned ->
            assertEquals(pinned.text, DailyHadithCatalog.find(pinned.id)?.text)
        }
    }

    @Test
    fun theSameLocalDateAlwaysReturnsTheSameEntry() {
        val date = LocalDate.of(2026, 6, 15)
        assertEquals(DailyHadithCatalog.forDate(date), DailyHadithCatalog.forDate(date))
    }

    @Test
    fun consecutiveDatesRotateDeterministicallyThroughAllFourEntries() {
        val start = LocalDate.of(2026, 6, 15)
        val selected = (0L..3L).map { offset ->
            DailyHadithCatalog.forDate(start.plusDays(offset))
        }

        val startIndex = DailyHadithCatalog.entries.indexOf(DailyHadithCatalog.forDate(start))
        val expectedRotation = List(4) { offset ->
            DailyHadithCatalog.entries[(startIndex + offset) % DailyHadithCatalog.entries.size]
        }
        assertEquals(expectedRotation, selected)
        assertEquals(4, selected.map { it.id }.distinct().size)
        assertNotEquals(selected[0].id, selected[1].id)
        assertNotEquals(selected[1].id, selected[2].id)
        assertNotEquals(selected[2].id, selected[3].id)
    }

    @Test
    fun everyEntryAppearsInTheRotation() {
        val start = LocalDate.of(2027, 1, 1)
        val selected = (0L..3L).map { offset ->
            DailyHadithCatalog.forDate(start.plusDays(offset))
        }

        assertEquals(DailyHadithCatalog.entries.map { it.id }.toSet(), selected.map { it.id }.toSet())
    }

    private data class ExpectedHadith(
        val id: String,
        val text: String,
        val collection: String,
        val reference: String,
        val narrator: String,
    )
}
