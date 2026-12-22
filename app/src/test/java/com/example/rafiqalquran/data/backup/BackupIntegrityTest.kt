package com.example.rafiqalquran.data.backup

import com.example.rafiqalquran.data.local.entity.ActivityCompletionEntity
import com.example.rafiqalquran.data.local.entity.BookmarkEntity
import com.example.rafiqalquran.data.local.entity.FavoriteEntity
import com.example.rafiqalquran.data.local.entity.ReadingProgressEntity
import com.example.rafiqalquran.data.local.entity.UserNoteEntity
import com.example.rafiqalquran.data.preferences.ThemeMode
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Structural checks applied to anything that comes from a file: duplicate identifiers, invalid
 * references, invalid dates and oversized payloads must all be rejected before they can touch
 * stored data.
 */
@RunWith(RobolectricTestRunner::class)
class BackupIntegrityTest {

    private val clock = 1_766_300_000_000L

    @Test
    fun duplicateNoteIdentifiersAreRejected() {
        val notes = listOf(note(id = "n1"), note(id = "n1"))

        assertThrows(BackupException.InvalidContent::class.java) {
            decode(payload(notes = notes))
        }
    }

    @Test
    fun duplicateBookmarkIdentifiersAreRejected() {
        val bookmarks = listOf(bookmark(id = "b1"), bookmark(id = "b1", locationId = "3:3"))

        assertThrows(BackupException.InvalidContent::class.java) {
            decode(payload(bookmarks = bookmarks))
        }
    }

    @Test
    fun duplicateBookmarkLocationsAreRejected() {
        val bookmarks = listOf(bookmark(id = "b1"), bookmark(id = "b2"))

        assertThrows(BackupException.InvalidContent::class.java) {
            decode(payload(bookmarks = bookmarks))
        }
    }

    @Test
    fun duplicateFavouriteTargetsAreRejected() {
        val favorites = listOf(favorite(id = "f1"), favorite(id = "f2"))

        assertThrows(BackupException.InvalidContent::class.java) {
            decode(payload(favorites = favorites))
        }
    }

    @Test
    fun duplicateActivityIdempotencyKeysAreRejected() {
        val activities = listOf(
            activity(id = "a1", idempotencyKey = "k1"),
            activity(id = "a2", idempotencyKey = "k1"),
        )

        assertThrows(BackupException.InvalidContent::class.java) {
            decode(payload(activities = activities))
        }
    }

    @Test
    fun duplicateReadingProgressSourcesAreRejected() {
        val progress = listOf(
            ReadingProgressEntity("p1", "quran-ayah", "ayah", "1:1", clock),
            ReadingProgressEntity("p2", "quran-ayah", "ayah", "2:2", clock),
        )

        assertThrows(BackupException.InvalidContent::class.java) {
            decode(payload(readingProgress = progress))
        }
    }

    @Test
    fun unknownTimeZonesAreRejected() {
        val activities = listOf(activity(timeZoneId = "Mars/Olympus"))

        assertThrows(BackupException.InvalidContent::class.java) {
            decode(payload(activities = activities))
        }
    }

    @Test
    fun impossibleLocalDatesAreRejected() {
        val activities = listOf(activity(localDate = "2026-02-30"))

        assertThrows(BackupException.InvalidContent::class.java) {
            decode(payload(activities = activities))
        }
    }

    @Test
    fun futureTimestampsBeyondTheSkewAreRejected() {
        val activities = listOf(activity(completedAt = clock + BackupFormat.MAX_FUTURE_SKEW_MILLIS + 1))

        assertThrows(BackupException.InvalidContent::class.java) {
            decode(payload(activities = activities))
        }
    }

    @Test
    fun oversizedPayloadsAreRejectedBeforeParsing() {
        val oversized = ByteArray(BackupFormat.MAX_BACKUP_BYTES + 1)

        val error = assertThrows(BackupException::class.java) {
            BackupEnvelope.parse(oversized)
        }

        assertTrue(error is BackupException.Malformed)
    }

    @Test
    fun validationMessagesDoNotEchoUserContent() {
        val secretBody = "سرّي جدًا"
        val notes = listOf(note(body = secretBody).copy(targetId = " "))

        val error = assertThrows(BackupException.InvalidContent::class.java) {
            decode(payload(notes = notes))
        }

        assertFalse(error.message.orEmpty().contains(secretBody))
    }

    @Test
    fun dataLayerSourcesContainNoLoggingCalls() {
        val candidates = listOf(
            File("src/main/java/com/example/rafiqalquran/data"),
            File("app/src/main/java/com/example/rafiqalquran/data"),
        )
        val root = candidates.firstOrNull { it.isDirectory }
            ?: throw AssertionError("data sources were not found from ${File(".").absolutePath}")

        val forbidden = listOf("android.util.Log", "println(", "printStackTrace", "System.out", "System.err")
        val offenders = root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                file.readLines().withIndex()
                    .filter { (_, line) -> forbidden.any { line.contains(it) } }
                    .map { (index, _) -> "${file.name}:${index + 1}" }
            }
            .toList()

        assertTrue("user data must not be logged: $offenders", offenders.isEmpty())
    }

    private fun decode(payload: BackupPayload): BackupPayload =
        BackupJson.decode(BackupJson.encode(payload), clock)

    private fun payload(
        readingProgress: List<ReadingProgressEntity> = emptyList(),
        bookmarks: List<BookmarkEntity> = emptyList(),
        favorites: List<FavoriteEntity> = emptyList(),
        notes: List<UserNoteEntity> = emptyList(),
        activities: List<ActivityCompletionEntity> = emptyList(),
    ) = BackupPayload(
        readingProgress = readingProgress,
        bookmarks = bookmarks,
        favorites = favorites,
        notes = notes,
        activities = activities,
        themeMode = ThemeMode.SYSTEM,
    )

    private fun bookmark(id: String, locationId: String = "2:255") = BookmarkEntity(
        id = id,
        contentSourceId = "quran-ayah",
        locationType = "ayah",
        locationId = locationId,
        label = null,
        createdAtEpochMillis = clock,
    )

    private fun favorite(id: String) = FavoriteEntity(
        id = id,
        contentSourceId = "quran-ayah",
        targetType = "ayah",
        targetId = "2:255",
        createdAtEpochMillis = clock,
    )

    private fun note(id: String = "n1", body: String = "ملاحظة") = UserNoteEntity(
        id = id,
        contentSourceId = "quran-ayah",
        targetType = "ayah",
        targetId = "2:255",
        body = body,
        createdAtEpochMillis = clock,
        updatedAtEpochMillis = clock,
    )

    private fun activity(
        id: String = "a1",
        idempotencyKey: String = "k1",
        localDate: String = "2025-12-21",
        timeZoneId: String = "UTC",
        completedAt: Long = clock,
    ) = ActivityCompletionEntity(
        id = id,
        activityType = "fajr_prayer",
        activityRef = null,
        completedAtUtcMillis = completedAt,
        localDate = localDate,
        timeZoneId = timeZoneId,
        idempotencyKey = idempotencyKey,
    )
}
