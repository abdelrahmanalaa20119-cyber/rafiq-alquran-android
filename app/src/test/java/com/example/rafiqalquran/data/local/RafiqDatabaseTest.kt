package com.example.rafiqalquran.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.example.rafiqalquran.data.local.entity.ActivityCompletionEntity
import com.example.rafiqalquran.data.local.entity.BookmarkEntity
import com.example.rafiqalquran.data.local.entity.FavoriteEntity
import com.example.rafiqalquran.data.local.entity.ReadingProgressEntity
import com.example.rafiqalquran.data.local.entity.UserNoteEntity
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RafiqDatabaseTest {

    private lateinit var database: RafiqDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            RafiqDatabase::class.java,
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun freshDatabaseReportsVersionOne() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "schema-${UUID.randomUUID()}.db"
        context.getDatabasePath(databaseName).parentFile?.mkdirs()
        val fileDatabase = Room.databaseBuilder(context, RafiqDatabase::class.java, databaseName)
            .allowMainThreadQueries()
            .build()
        try {
            val sqlite = fileDatabase.openHelper.readableDatabase
            sqlite.query("PRAGMA user_version").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(RafiqDatabase.SCHEMA_VERSION, cursor.getInt(0))
            }
            val tables = mutableSetOf<String>()
            sqlite.query("SELECT name FROM sqlite_master WHERE type = 'table'").use { cursor ->
                while (cursor.moveToNext()) {
                    tables += cursor.getString(0)
                }
            }
            assertTrue(
                tables.containsAll(
                    listOf(
                        "reading_progress",
                        "bookmarks",
                        "favorites",
                        "user_notes",
                        "activity_completion",
                    ),
                ),
            )
        } finally {
            fileDatabase.close()
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun bookmarksTableDeclaresAUniqueIndex() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "indices-${UUID.randomUUID()}.db"
        context.getDatabasePath(databaseName).parentFile?.mkdirs()
        val fileDatabase = Room.databaseBuilder(context, RafiqDatabase::class.java, databaseName)
            .allowMainThreadQueries()
            .build()
        try {
            val uniqueIndices = mutableSetOf<String>()
            fileDatabase.openHelper.readableDatabase
                .query("PRAGMA index_list('bookmarks')")
                .use { cursor ->
                    val nameIndex = cursor.getColumnIndex("name")
                    val uniqueIndex = cursor.getColumnIndex("unique")
                    while (cursor.moveToNext()) {
                        if (cursor.getInt(uniqueIndex) == 1) {
                            uniqueIndices += cursor.getString(nameIndex)
                        }
                    }
                }
            assertTrue(uniqueIndices.isNotEmpty())
        } finally {
            fileDatabase.close()
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun readingProgressKeepsOneRowPerContentSource() = runBlocking {
        val dao = database.readingProgressDao()

        val first = dao.upsert(progress(locationId = "2:255", timestamp = 1_700_000_000_000))
        val second = dao.upsert(progress(locationId = "2:256", timestamp = 1_700_000_100_000))

        assertEquals(first.id, second.id)
        val stored = dao.getAll()
        assertEquals(1, stored.size)
        assertEquals("2:256", stored.single().locationId)
        assertEquals(1_700_000_100_000, stored.single().updatedAtEpochMillis)
    }

    @Test
    fun readingProgressIsSeparatedPerSource() = runBlocking {
        val dao = database.readingProgressDao()

        dao.upsert(progress(locationId = "1:1", timestamp = 1_700_000_000_000))
        dao.upsert(
            progress(locationId = "page-3", timestamp = 1_700_000_000_500)
                .copy(contentSourceId = "mushaf-pages"),
        )

        assertEquals(2, dao.getAll().size)
        assertEquals("1:1", dao.getBySource("quran-ayah")?.locationId)
        assertEquals("page-3", dao.getBySource("mushaf-pages")?.locationId)
    }

    @Test
    fun bookmarkInsertReadUpdateDelete() = runBlocking {
        val dao = database.bookmarkDao()
        val bookmark = bookmark()

        assertTrue(dao.insertIfAbsent(bookmark))
        assertEquals(bookmark, dao.getById(bookmark.id))

        dao.update(bookmark.copy(label = "آية الكرسي"))
        assertEquals("آية الكرسي", dao.getById(bookmark.id)?.label)

        assertEquals(1, dao.deleteById(bookmark.id))
        assertEquals(0, dao.getAll().size)
    }

    @Test
    fun duplicateBookmarkLocationIsRejected() = runBlocking {
        val dao = database.bookmarkDao()
        val bookmark = bookmark()

        assertTrue(dao.insertIfAbsent(bookmark))
        assertFalse(dao.insertIfAbsent(bookmark.copy(id = UUID.randomUUID().toString())))

        val thrown = runCatching { dao.insert(bookmark.copy(id = UUID.randomUUID().toString())) }
            .exceptionOrNull()
        assertTrue(thrown is SQLiteConstraintException)
        assertEquals(1, dao.getAll().size)
    }

    @Test
    fun deletingOneBookmarkKeepsTheOthers() = runBlocking {
        val dao = database.bookmarkDao()
        val kept = bookmark(id = "kept", locationId = "1:1")
        val removed = bookmark(id = "removed", locationId = "1:2")

        dao.insertIfAbsent(kept)
        dao.insertIfAbsent(removed)
        dao.deleteById(removed.id)

        assertEquals(listOf(kept), dao.getAll())
    }

    @Test
    fun favoriteInsertIfAbsentRejectsDuplicateTarget() = runBlocking {
        val dao = database.favoriteDao()
        val favorite = FavoriteEntity(
            id = "f1",
            contentSourceId = "quran-ayah",
            targetType = "ayah",
            targetId = "2:255",
            createdAtEpochMillis = 1_700_000_000_000,
        )

        assertTrue(dao.insertIfAbsent(favorite))
        assertFalse(dao.insertIfAbsent(favorite.copy(id = "f2")))
        assertEquals(1, dao.getAll().size)
    }

    @Test
    fun notesAllowSeveralNotesPerTargetAndTrackUpdates() = runBlocking {
        val dao = database.userNoteDao()
        val first = note(id = "n1", body = "أول ملاحظة", createdAt = 1_700_000_000_000)
        val second = note(id = "n2", body = "ثاني ملاحظة", createdAt = 1_700_000_001_000)

        dao.insert(first)
        dao.insert(second)
        assertEquals(2, dao.observeByTarget("quran-ayah", "ayah", "2:255").first().size)

        dao.update(first.copy(body = "ملاحظة معدلة", updatedAtEpochMillis = 1_700_000_500_000))
        val updated = dao.getById(first.id)
        assertEquals("ملاحظة معدلة", updated?.body)
        assertEquals(1_700_000_000_000, updated?.createdAtEpochMillis)
        assertEquals(1_700_000_500_000, updated?.updatedAtEpochMillis)
    }

    @Test
    fun activityCompletionIsIdempotentPerIdempotencyKey() = runBlocking {
        val dao = database.activityCompletionDao()
        val event = activity(idempotencyKey = "fajr-2026-12-21")

        assertTrue(dao.insertIgnoringDuplicate(event) > 0)
        assertEquals(-1L, dao.insertIgnoringDuplicate(event.copy(id = UUID.randomUUID().toString())))
        assertEquals(1, dao.count())
    }

    @Test
    fun activityCompletionKeepsHistoricalTimestampsVerbatim() = runBlocking {
        val dao = database.activityCompletionDao()

        dao.insertIgnoringDuplicate(
            activity(
                idempotencyKey = "old",
                completedAt = 1_600_000_000_000,
                localDate = "2020-09-13",
            ),
        )
        dao.insertIgnoringDuplicate(activity(idempotencyKey = "new"))

        val stored = dao.getAll().associateBy { it.idempotencyKey }
        assertEquals(1_600_000_000_000, stored.getValue("old").completedAtUtcMillis)
        assertEquals(1_766_000_000_000, stored.getValue("new").completedAtUtcMillis)
        assertEquals(listOf("2026-12-21", "2020-09-13"), dao.observeCompletedDates().first())
    }

    @Test
    fun failedTransactionLeavesNoPartialRows() = runBlocking {
        val dao = database.bookmarkDao()

        runCatching {
            database.withTransaction {
                dao.insert(bookmark())
                throw IllegalStateException("simulated failure")
            }
        }

        assertEquals(0, dao.getAll().size)
    }

    @Test
    fun providerSharesOneInstanceUntilClosed() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val first = RafiqDatabaseProvider.get(context)
        val second = RafiqDatabaseProvider.get(context)
        assertSame(first, second)

        RafiqDatabaseProvider.close()
        val third = RafiqDatabaseProvider.get(context)
        assertNotSame(first, third)

        RafiqDatabaseProvider.close()
    }

    private fun progress(locationId: String, timestamp: Long) = ReadingProgressEntity(
        id = UUID.randomUUID().toString(),
        contentSourceId = "quran-ayah",
        locationType = "ayah",
        locationId = locationId,
        updatedAtEpochMillis = timestamp,
    )

    private fun bookmark(
        id: String = "b1",
        locationId: String = "2:255",
    ) = BookmarkEntity(
        id = id,
        contentSourceId = "quran-ayah",
        locationType = "ayah",
        locationId = locationId,
        label = null,
        createdAtEpochMillis = 1_700_000_000_000,
    )

    private fun note(id: String, body: String, createdAt: Long) = UserNoteEntity(
        id = id,
        contentSourceId = "quran-ayah",
        targetType = "ayah",
        targetId = "2:255",
        body = body,
        createdAtEpochMillis = createdAt,
        updatedAtEpochMillis = createdAt,
    )

    private fun activity(
        idempotencyKey: String,
        completedAt: Long = 1_766_000_000_000,
        localDate: String = "2026-12-21",
    ) = ActivityCompletionEntity(
        id = UUID.randomUUID().toString(),
        activityType = "fajr_prayer",
        activityRef = null,
        completedAtUtcMillis = completedAt,
        localDate = localDate,
        timeZoneId = "UTC",
        idempotencyKey = idempotencyKey,
    )
}
