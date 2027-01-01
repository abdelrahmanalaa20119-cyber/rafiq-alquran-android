package com.example.rafiqalquran.data.dhikr

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DhikrCatalogTest {

    private val expectedTexts = listOf(
        "سبحان الله العظيم، سبحان الله وبحمده",
        "سبحان الله وبحمده",
        "لا إله إلا الله وحده لا شريك له، له الملك وله الحمد، وهو على كل شيء قدير",
        "لا حول ولا قوة إلا بالله",
    )

    @Test
    fun exactlyFourCuratedEntriesUseTheSuppliedArabicText() {
        assertEquals(4, DailyDhikrCatalog.entries.size)
        assertEquals(expectedTexts, DailyDhikrCatalog.entries.map { it.text })
    }

    @Test
    fun everyEntryKeepsItsVerifiedCollectionsAndHadithNumbers() {
        val references = DailyDhikrCatalog.entries.associate { entry ->
            entry.id to entry.references.map { "${it.collection} ${it.hadithNumber}" }
        }

        assertEquals(
            listOf("صحيح البخاري 6406", "صحيح مسلم 2694"),
            references["subhan-allah-al-azeem"],
        )
        assertEquals(listOf("صحيح البخاري 6405"), references["subhan-allah-wa-bihamdih"])
        assertEquals(
            listOf("صحيح البخاري 3293", "صحيح مسلم 2691"),
            references["tahlil"],
        )
        assertEquals(
            listOf("صحيح البخاري 6384", "صحيح مسلم 2704"),
            references["hawqala"],
        )
    }

    @Test
    fun everyEntryKeepsTheSuppliedNarrator() {
        assertEquals(
            listOf("أبو هريرة", "أبو هريرة", "أبو هريرة", "أبو موسى الأشعري"),
            DailyDhikrCatalog.entries.map { it.narrator },
        )
    }

    @Test
    fun onlyTheTwoNarrationsWithAStatedNumberHaveTargets() {
        assertEquals(
            listOf(null, 100, 100, null),
            DailyDhikrCatalog.entries.map { it.targetCount },
        )
        assertNull(DailyDhikrCatalog.entries[0].targetCount)
        assertNull(DailyDhikrCatalog.entries[3].targetCount)
    }

    @Test
    fun theSameLocalDateAlwaysSelectsTheSameEntry() {
        val date = LocalDate.of(2026, 6, 15)

        assertEquals(DailyDhikrCatalog.forDate(date), DailyDhikrCatalog.forDate(date))
        assertEquals(
            DailyDhikrCatalog.entries[
                Math.floorMod(date.toEpochDay(), DailyDhikrCatalog.entries.size.toLong()).toInt()
            ],
            DailyDhikrCatalog.forDate(date),
        )
    }

    @Test
    fun aDifferentLocalDateRotatesDeterministically() {
        val date = LocalDate.of(2026, 6, 15)

        assertNotEquals(
            DailyDhikrCatalog.forDate(date),
            DailyDhikrCatalog.forDate(date.plusDays(1)),
        )
        assertEquals(
            DailyDhikrCatalog.forDate(date),
            DailyDhikrCatalog.forDate(date.plusDays(4)),
        )
    }

    @Test
    fun unknownIdsAreNotInvented() {
        assertNull(DailyDhikrCatalog.find("not-a-curated-entry"))
    }
}
