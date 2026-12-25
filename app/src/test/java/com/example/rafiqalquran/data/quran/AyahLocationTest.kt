package com.example.rafiqalquran.data.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The stored location is the only thing tying user data to a verse, so its encoding must round-trip
 * exactly and must never turn a malformed value into a plausible-looking verse.
 */
@RunWith(RobolectricTestRunner::class)
class AyahLocationTest {

    @Test
    fun encodesAsSurahColonAyah() {
        assertEquals("2:255", AyahLocation.encode(QuranReference(2, 255)))
        assertEquals("1:1", AyahLocation.encode(QuranReference(1, 1)))
        assertEquals("114:6", AyahLocation.encode(QuranReference(114, 6)))
    }

    @Test
    fun decodeInvertsEncodeForEveryCornerOfTheCorpus() {
        val references = listOf(
            QuranReference(1, 1),
            QuranReference(1, 7),
            QuranReference(2, 255),
            QuranReference(9, 129),
            QuranReference(114, 6),
        )
        references.forEach { reference ->
            assertEquals(reference, AyahLocation.decode(AyahLocation.encode(reference)))
        }
    }

    @Test
    fun decodeRejectsMalformedValues() {
        val malformed = listOf(
            null,
            "",
            "   ",
            "2",
            "2:",
            ":2",
            "2:255:1",
            "two:255",
            "2:two",
            "0:1",
            "115:1",
            "-1:5",
            "1:0",
            "1:-3",
            " 2:255",
            "2:255 ",
            "2.255",
        )
        malformed.forEach { value ->
            assertNull("expected null for <$value>", AyahLocation.decode(value))
        }
    }

    @Test
    fun resolveRejectsVersesTheEditionDoesNotHave() {
        val content = QuranTestAssets.content

        assertEquals(QuranReference(1, 1), AyahLocation.resolve(content, "1:1"))
        assertEquals(QuranReference(114, 6), AyahLocation.resolve(content, "114:6"))
        // Surah 1 has seven verses, so 1:8 exists only as a well-formed string.
        assertNull(AyahLocation.resolve(content, "1:8"))
        assertNull(AyahLocation.resolve(content, "114:7"))
        assertNull(AyahLocation.resolve(content, "115:1"))
        assertNull(AyahLocation.resolve(content, "not-a-location"))
    }
}
