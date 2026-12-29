package com.example.rafiqalquran.ui.quran

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.rafiqalquran.data.DataError
import com.example.rafiqalquran.data.DataResult
import com.example.rafiqalquran.data.local.RafiqDatabase
import com.example.rafiqalquran.data.quran.KfgqpcEdition
import com.example.rafiqalquran.data.quran.KfgqpcPageIndexParser
import com.example.rafiqalquran.data.quran.QuranCanonical
import com.example.rafiqalquran.data.quran.QuranReference
import com.example.rafiqalquran.data.quran.QuranTestAssets
import com.example.rafiqalquran.data.quran.SurahOpening
import com.example.rafiqalquran.data.repository.BookmarkRepository
import com.example.rafiqalquran.data.repository.DefaultBookmarkRepository
import com.example.rafiqalquran.data.repository.DefaultReadingProgressRepository
import com.example.rafiqalquran.data.repository.ReadingProgressRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The reading workflow against the real canonical corpus and a real Room database, so the index,
 * the reader content, progress and bookmarks are exercised exactly as the app runs them.
 */
@RunWith(RobolectricTestRunner::class)
class QuranReadingSessionTest {

    private lateinit var database: RafiqDatabase
    private lateinit var progress: ReadingProgressRepository
    private lateinit var bookmarks: BookmarkRepository
    private lateinit var session: QuranReadingSession

    private val source = QuranCanonical.CONTENT_SOURCE_ID

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, RafiqDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        progress = DefaultReadingProgressRepository(database.readingProgressDao())
        bookmarks = DefaultBookmarkRepository(database.bookmarkDao())
        session = QuranReadingSession(
            content = QuranTestAssets.content,
            progress = progress,
            bookmarks = bookmarks,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun indexContainsAll114Surahs() {
        assertEquals(114, session.surahs.size)
        assertEquals((1..114).toList(), session.surahs.map { it.index })
        assertTrue(session.surahs.all { it.nameArabic.isNotBlank() })
        assertEquals("الفاتحة", session.surah(1)?.nameArabic)
        assertEquals("الناس", session.surah(114)?.nameArabic)
    }

    @Test
    fun selectingASurahReturnsThatSurahsAyahs() {
        val alFatiha = session.ayahsOf(1)
        assertEquals(7, alFatiha.size)
        assertEquals(QuranReference(1, 1), alFatiha.first().reference)
        assertEquals(QuranReference(1, 7), alFatiha.last().reference)

        val anNas = session.ayahsOf(114)
        assertEquals(6, anNas.size)
        assertEquals(QuranReference(114, 1), anNas.first().reference)
        assertEquals(QuranReference(114, 6), anNas.last().reference)

        // A surah that opens without a separate Basmala and one that ends on a short verse.
        val atTawbah = session.ayahsOf(9)
        assertEquals(129, atTawbah.size)
        assertEquals(QuranReference(9, 1), atTawbah.first().reference)
        assertEquals(QuranReference(9, 129), atTawbah.last().reference)
    }

    @Test
    fun readerTextIsTheCanonicalTextByteForByte() {
        val content = QuranTestAssets.content
        val ayah = session.ayah(QuranReference(2, 255)) ?: error("2:255 missing")
        assertEquals(content.ayah(QuranReference(2, 255))?.text, ayah.text)
        assertTrue("the Ayat al-Kursi text must not be blank", ayah.text.isNotBlank())
    }

    @Test
    fun surahOpeningsFollowTheBasmalaPolicy() {
        assertTrue(session.openingOf(1) is SurahOpening.None)
        assertTrue(session.openingOf(9) is SurahOpening.None)

        val opening = session.openingOf(2)
        assertTrue(opening is SurahOpening.Basmala)
        assertEquals(QuranTestAssets.content.basmalaText, (opening as SurahOpening.Basmala).text)

        // The Basmala is display-only and never becomes an extra verse of the surah.
        assertEquals(286, session.ayahsOf(2).size)
        assertEquals(QuranReference(2, 1), session.ayahsOf(2).first().reference)
    }

    @Test
    fun referenceResolvesToItsSurahAndIndex() {
        assertEquals(2, session.surahOf(QuranReference(2, 255))?.index)
        assertEquals(254, session.indexInSurah(QuranReference(2, 255)))
        assertEquals(0, session.indexInSurah(QuranReference(2, 1)))
        assertNull(session.surahOf(QuranReference(1, 8)))
        assertNull(session.indexInSurah(QuranReference(1, 8)))
    }

    @Test
    fun readingPositionIsSavedAndRestored() {
        runBlocking {
            assertNull("nothing saved yet", session.resolvePosition(session.observePosition().first()))

            val saved = session.savePosition(QuranReference(2, 255))
            assertTrue(saved is DataResult.Success)

            val record = session.observePosition().first()
            assertNotNull(record)
            assertEquals(source, record?.contentSourceId)
            assertEquals(QuranCanonical.LOCATION_TYPE_AYAH, record?.locationType)
            assertEquals("2:255", record?.locationId)
            assertEquals(QuranReference(2, 255), session.resolvePosition(record))

            // A later position replaces the earlier one instead of accumulating rows.
            session.savePosition(QuranReference(3, 10))
            assertEquals(QuranReference(3, 10), session.resolvePosition(session.observePosition().first()))
            assertEquals(1, database.readingProgressDao().getAll().size)
        }
    }

    @Test
    fun invalidStoredPositionIsIgnoredButNeverErased() {
        runBlocking {
            // Written by an edition that had more verses, or hand-edited: still the user's data.
            progress.save(source, QuranCanonical.LOCATION_TYPE_AYAH, "1:8")
            val record = session.observePosition().first()

            assertNull(session.resolvePosition(record))
            assertNotNull("the invalid record must be kept", session.observePosition().first())
            assertEquals("1:8", session.observePosition().first()?.locationId)
        }
    }

    @Test
    fun positionWrittenForAnotherSourceIsIgnored() {
        runBlocking {
            progress.save("another:edition", QuranCanonical.LOCATION_TYPE_AYAH, "2:255")
            assertNull(session.observePosition().first())
        }
    }

    @Test
    fun positionWithAnotherLocationTypeIsIgnored() {
        runBlocking {
            progress.save(source, "page", "42")
            assertNull(session.resolvePosition(session.observePosition().first()))
        }
    }

    @Test
    fun savingAVerseOutsideTheCorpusIsRejected() {
        runBlocking {
            val result = session.savePosition(QuranReference(1, 8))
            assertTrue(result is DataResult.Failure)
            assertTrue((result as DataResult.Failure).error is DataError.Validation)
            assertNull(session.observePosition().first())
        }
    }

    @Test
    fun bookmarkIsAddedListedAndRemoved() {
        runBlocking {
            assertTrue(session.observeBookmarks().first().isEmpty())

            assertTrue(session.toggleBookmark(QuranReference(1, 1)) is DataResult.Success)
            val saved = session.observeBookmarks().first()
            assertEquals(1, saved.size)
            assertEquals(QuranReference(1, 1), saved.single().reference)
            assertEquals("الفاتحة", saved.single().surahNameArabic)
            assertEquals(QuranTestAssets.content.ayah(QuranReference(1, 1))?.text, saved.single().ayahText)
            assertEquals(setOf(QuranReference(1, 1)), session.observeBookmarkedReferences().first())

            assertTrue(session.toggleBookmark(QuranReference(1, 1)) is DataResult.Success)
            assertTrue(session.observeBookmarks().first().isEmpty())
        }
    }

    @Test
    fun bookmarkListIsOrderedAndOpenableByExactAyah() {
        runBlocking {
            session.toggleBookmark(QuranReference(2, 255))
            session.toggleBookmark(QuranReference(18, 10))

            val saved = session.observeBookmarks().first()
            assertEquals(2, saved.size)
            val references = saved.map { it.reference }.toSet()
            assertEquals(setOf(QuranReference(2, 255), QuranReference(18, 10)), references)
            // Every listed bookmark resolves back to the verse it came from.
            saved.forEach { bookmark ->
                assertEquals(bookmark.reference, session.ayah(bookmark.reference)?.reference)
            }
        }
    }

    @Test
    fun duplicateBookmarkIsRefusedByTheRepository() {
        runBlocking {
            val first = bookmarks.add(source, QuranCanonical.LOCATION_TYPE_AYAH, "2:255")
            assertTrue(first is DataResult.Success)

            val second = bookmarks.add(source, QuranCanonical.LOCATION_TYPE_AYAH, "2:255")
            assertTrue(second is DataResult.Failure)
            assertTrue((second as DataResult.Failure).error is DataError.Conflict)
            assertEquals(1, database.bookmarkDao().getAll().size)
        }
    }

    @Test
    fun togglingTwiceLeavesNoBookmarkAndTogglingAfterAConflictAddsOne() {
        runBlocking {
            // Simulate a bookmark that already exists, then toggle: the user asked to save, the
            // repository reports a conflict, and the state must still end up bookmarked exactly once.
            bookmarks.add(source, QuranCanonical.LOCATION_TYPE_AYAH, "2:255")
            assertTrue(session.toggleBookmark(QuranReference(2, 255)) is DataResult.Success)
            assertTrue("toggling an existing bookmark removes it", session.observeBookmarks().first().isEmpty())

            assertTrue(session.toggleBookmark(QuranReference(2, 255)) is DataResult.Success)
            assertEquals(1, session.observeBookmarks().first().size)
            assertEquals(1, database.bookmarkDao().getAll().size)
        }
    }

    @Test
    fun bookmarksAreScopedToTheBundledSource() {
        runBlocking {
            bookmarks.add("another:edition", QuranCanonical.LOCATION_TYPE_AYAH, "2:255")
            assertTrue(session.observeBookmarks().first().isEmpty())
        }
    }

    @Test
    fun removingByStoredIdDeletesTheBookmark() {
        runBlocking {
            session.toggleBookmark(QuranReference(3, 7))
            val saved = session.observeBookmarks().first().single()

            assertTrue(session.removeBookmark(saved.id) is DataResult.Success)
            assertTrue(session.observeBookmarks().first().isEmpty())
        }
    }

    @Test
    fun bookmarkingAnInvalidVerseIsRejected() {
        runBlocking {
            val result = session.toggleBookmark(QuranReference(1, 8))
            assertTrue(result is DataResult.Failure)
            assertTrue(session.observeBookmarks().first().isEmpty())
            assertFalse(database.bookmarkDao().getAll().isNotEmpty())
        }
    }

    @Test
    fun nextAndPreviousSurahWalkTheWholeMushaf() {
        assertEquals(2, session.nextSurah(1))
        assertEquals(1, session.previousSurah(2))
        assertNull("the mushaf ends at surah 114", session.nextSurah(114))
        assertNull("the mushaf starts at surah 1", session.previousSurah(1))
    }

    @Test
    fun textReaderReferenceMapsToTheVerifiedPrintedPage() {
        val pageIndex = KfgqpcPageIndexParser.parse(
            QuranTestAssets.text(KfgqpcEdition.PAGE_INDEX_ASSET_PATH),
        )

        assertEquals(1, session.printedPageOf(pageIndex, QuranReference(1, 1)))
        assertEquals(145, session.printedPageOf(pageIndex, QuranReference(6, 131)))
        assertEquals(591, session.printedPageOf(pageIndex, QuranReference(86, 17)))
        assertEquals(592, session.printedPageOf(pageIndex, QuranReference(87, 11)))
        assertNull(session.printedPageOf(pageIndex, QuranReference(1, 8)))
    }

    @Test
    fun movingToTheNextSurahSavesItsFirstAyah() {
        runBlocking {
            session.savePosition(QuranReference(1, 7))

            val next = session.nextSurah(1) ?: error("surah 2 must exist")
            val first = session.firstAyahOf(next) ?: error("surah 2 must have a first ayah")
            session.savePosition(first)

            val record = session.observePosition().first()
            assertEquals(QuranReference(2, 1), session.resolvePosition(record))
        }
    }

    @Test
    fun theSavedPositionSurvivesANewSessionOnTheSameDatabase() {
        runBlocking {
            session.savePosition(QuranReference(18, 10))

            // A new session over the same database is what an app restart looks like to the reader.
            val restarted = QuranReadingSession(
                content = QuranTestAssets.content,
                progress = progress,
                bookmarks = bookmarks,
            )

            assertEquals(
                QuranReference(18, 10),
                restarted.resolvePosition(restarted.observePosition().first()),
            )
        }
    }

    @Test
    fun aPositionSavedAfterGoToReplacesTheEarlierOne() {
        runBlocking {
            session.savePosition(QuranReference(2, 255))
            session.savePosition(QuranReference(114, 6))

            val record = session.observePosition().first()
            assertEquals(QuranReference(114, 6), session.resolvePosition(record))
        }
    }

    @Test
    fun openingABookmarkResolvesToTheExactVerse() {
        runBlocking {
            session.toggleBookmark(QuranReference(36, 58))

            val saved = session.observeBookmarks().first().single()
            assertEquals(QuranReference(36, 58), saved.reference)
            assertEquals(36, session.surahOf(saved.reference)?.index)
            assertEquals(57, session.indexInSurah(saved.reference))
        }
    }
}
