package com.example.rafiqalquran.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.rafiqalquran.data.local.entity.BookmarkEntity
import com.example.rafiqalquran.data.local.entity.ReadingProgressEntity
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verifies real on-device SQLite behaviour: data must survive closing and reopening the database
 * file, and the stored schema must match the exported schema (Room validates identity on open).
 */
@RunWith(AndroidJUnit4::class)
class RafiqDatabaseInstrumentedTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun userDataSurvivesClosingAndReopeningTheDatabase() = runBlocking {
        val databaseName = "instrumented-${UUID.randomUUID()}.db"
        context.deleteDatabase(databaseName)
        try {
            val first = Room.databaseBuilder(context, RafiqDatabase::class.java, databaseName).build()
            first.bookmarkDao().insert(
                BookmarkEntity(
                    id = "b1",
                    contentSourceId = "quran-ayah",
                    locationType = "ayah",
                    locationId = "2:255",
                    label = "آية الكرسي",
                    createdAtEpochMillis = 1_766_300_000_000,
                ),
            )
            first.readingProgressDao().upsert(
                ReadingProgressEntity(
                    id = "p1",
                    contentSourceId = "quran-ayah",
                    locationType = "ayah",
                    locationId = "2:255",
                    updatedAtEpochMillis = 1_766_300_000_000,
                ),
            )
            first.close()

            val second = Room.databaseBuilder(context, RafiqDatabase::class.java, databaseName).build()
            assertEquals(1, second.bookmarkDao().getAll().size)
            assertEquals("2:255", second.readingProgressDao().getAll().single().locationId)
            second.close()
        } finally {
            context.deleteDatabase(databaseName)
        }
    }
}
