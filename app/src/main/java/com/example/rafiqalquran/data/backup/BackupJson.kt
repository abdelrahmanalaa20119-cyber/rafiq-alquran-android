package com.example.rafiqalquran.data.backup

import com.example.rafiqalquran.data.local.entity.ActivityCompletionEntity
import com.example.rafiqalquran.data.local.entity.BookmarkEntity
import com.example.rafiqalquran.data.local.entity.FavoriteEntity
import com.example.rafiqalquran.data.local.entity.ReadingProgressEntity
import com.example.rafiqalquran.data.local.entity.UserNoteEntity
import com.example.rafiqalquran.data.preferences.ThemeMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * User-owned data contained in a backup.
 *
 * Only persisted user records and supported settings are represented: no Quran text, page
 * images, fonts, audio, cache files, device paths or credentials can appear here.
 */
data class BackupPayload(
    val readingProgress: List<ReadingProgressEntity>,
    val bookmarks: List<BookmarkEntity>,
    val favorites: List<FavoriteEntity>,
    val notes: List<UserNoteEntity>,
    val activities: List<ActivityCompletionEntity>,
    val themeMode: ThemeMode,
) {

    val totalRecords: Int
        get() = readingProgress.size + bookmarks.size + favorites.size + notes.size + activities.size
}

internal object BackupJson {

    private const val KEY_READING_PROGRESS = "readingProgress"
    private const val KEY_BOOKMARKS = "bookmarks"
    private const val KEY_FAVORITES = "favorites"
    private const val KEY_NOTES = "notes"
    private const val KEY_ACTIVITIES = "activities"
    private const val KEY_PREFERENCES = "preferences"
    private const val KEY_THEME_MODE = "themeMode"
    private const val KEY_CAPTURED_AT = "capturedAtEpochMillis"

    private const val FIELD_ID = "id"
    private const val FIELD_CONTENT_SOURCE_ID = "contentSourceId"
    private const val FIELD_LOCATION_TYPE = "locationType"
    private const val FIELD_LOCATION_ID = "locationId"
    private const val FIELD_UPDATED_AT = "updatedAtEpochMillis"
    private const val FIELD_LABEL = "label"
    private const val FIELD_CREATED_AT = "createdAtEpochMillis"
    private const val FIELD_TARGET_TYPE = "targetType"
    private const val FIELD_TARGET_ID = "targetId"
    private const val FIELD_BODY = "body"
    private const val FIELD_ACTIVITY_TYPE = "activityType"
    private const val FIELD_ACTIVITY_REF = "activityRef"
    private const val FIELD_COMPLETED_AT = "completedAtUtcMillis"
    private const val FIELD_LOCAL_DATE = "localDate"
    private const val FIELD_TIME_ZONE_ID = "timeZoneId"
    private const val FIELD_IDEMPOTENCY_KEY = "idempotencyKey"

    fun encode(payload: BackupPayload): String = encodeObject(payload).toString()

    fun decode(json: String, nowEpochMillis: Long = System.currentTimeMillis()): BackupPayload =
        try {
            decodeObject(JSONObject(json), nowEpochMillis)
        } catch (error: JSONException) {
            throw BackupException.InvalidContent("Backup payload is not valid JSON")
        }

    fun encodeSnapshot(snapshot: RestoreSnapshot): String =
        encodeObject(snapshot.payload)
            .put(KEY_CAPTURED_AT, snapshot.capturedAtEpochMillis)
            .toString()

    fun decodeSnapshot(json: String, nowEpochMillis: Long = System.currentTimeMillis()): RestoreSnapshot =
        try {
            val root = JSONObject(json)
            RestoreSnapshot(
                payload = decodeObject(root, nowEpochMillis),
                capturedAtEpochMillis = root.getLong(KEY_CAPTURED_AT),
            )
        } catch (error: JSONException) {
            throw BackupException.InvalidContent("Restore journal is not valid JSON")
        }

    private fun encodeObject(payload: BackupPayload): JSONObject = JSONObject().apply {
        put(
            KEY_READING_PROGRESS,
            JSONArray().apply {
                payload.readingProgress.forEach { progress ->
                    put(
                        JSONObject().apply {
                            put(FIELD_ID, progress.id)
                            put(FIELD_CONTENT_SOURCE_ID, progress.contentSourceId)
                            put(FIELD_LOCATION_TYPE, progress.locationType)
                            put(FIELD_LOCATION_ID, progress.locationId)
                            put(FIELD_UPDATED_AT, progress.updatedAtEpochMillis)
                        },
                    )
                }
            },
        )
        put(
            KEY_BOOKMARKS,
            JSONArray().apply {
                payload.bookmarks.forEach { bookmark ->
                    put(
                        JSONObject().apply {
                            put(FIELD_ID, bookmark.id)
                            put(FIELD_CONTENT_SOURCE_ID, bookmark.contentSourceId)
                            put(FIELD_LOCATION_TYPE, bookmark.locationType)
                            put(FIELD_LOCATION_ID, bookmark.locationId)
                            put(FIELD_LABEL, bookmark.label ?: JSONObject.NULL)
                            put(FIELD_CREATED_AT, bookmark.createdAtEpochMillis)
                        },
                    )
                }
            },
        )
        put(
            KEY_FAVORITES,
            JSONArray().apply {
                payload.favorites.forEach { favorite ->
                    put(
                        JSONObject().apply {
                            put(FIELD_ID, favorite.id)
                            put(FIELD_CONTENT_SOURCE_ID, favorite.contentSourceId)
                            put(FIELD_TARGET_TYPE, favorite.targetType)
                            put(FIELD_TARGET_ID, favorite.targetId)
                            put(FIELD_CREATED_AT, favorite.createdAtEpochMillis)
                        },
                    )
                }
            },
        )
        put(
            KEY_NOTES,
            JSONArray().apply {
                payload.notes.forEach { note ->
                    put(
                        JSONObject().apply {
                            put(FIELD_ID, note.id)
                            put(FIELD_CONTENT_SOURCE_ID, note.contentSourceId)
                            put(FIELD_TARGET_TYPE, note.targetType)
                            put(FIELD_TARGET_ID, note.targetId)
                            put(FIELD_BODY, note.body)
                            put(FIELD_CREATED_AT, note.createdAtEpochMillis)
                            put(FIELD_UPDATED_AT, note.updatedAtEpochMillis)
                        },
                    )
                }
            },
        )
        put(
            KEY_ACTIVITIES,
            JSONArray().apply {
                payload.activities.forEach { activity ->
                    put(
                        JSONObject().apply {
                            put(FIELD_ID, activity.id)
                            put(FIELD_ACTIVITY_TYPE, activity.activityType)
                            put(FIELD_ACTIVITY_REF, activity.activityRef ?: JSONObject.NULL)
                            put(FIELD_COMPLETED_AT, activity.completedAtUtcMillis)
                            put(FIELD_LOCAL_DATE, activity.localDate)
                            put(FIELD_TIME_ZONE_ID, activity.timeZoneId)
                            put(FIELD_IDEMPOTENCY_KEY, activity.idempotencyKey)
                        },
                    )
                }
            },
        )
        put(
            KEY_PREFERENCES,
            JSONObject().apply { put(KEY_THEME_MODE, payload.themeMode.name) },
        )
    }

    private fun decodeObject(root: JSONObject, now: Long): BackupPayload {
        val readingProgress = decodeArray(root, KEY_READING_PROGRESS) { item, index ->
            val context = "$KEY_READING_PROGRESS[$index]"
            ReadingProgressEntity(
                id = item.requiredString(FIELD_ID, context),
                contentSourceId = item.requiredString(FIELD_CONTENT_SOURCE_ID, context),
                locationType = item.requiredString(FIELD_LOCATION_TYPE, context),
                locationId = item.requiredString(FIELD_LOCATION_ID, context),
                updatedAtEpochMillis = item.requiredTimestamp(FIELD_UPDATED_AT, context, now),
            )
        }
        val bookmarks = decodeArray(root, KEY_BOOKMARKS) { item, index ->
            val context = "$KEY_BOOKMARKS[$index]"
            BookmarkEntity(
                id = item.requiredString(FIELD_ID, context),
                contentSourceId = item.requiredString(FIELD_CONTENT_SOURCE_ID, context),
                locationType = item.requiredString(FIELD_LOCATION_TYPE, context),
                locationId = item.requiredString(FIELD_LOCATION_ID, context),
                label = item.optionalString(FIELD_LABEL),
                createdAtEpochMillis = item.requiredTimestamp(FIELD_CREATED_AT, context, now),
            )
        }
        val favorites = decodeArray(root, KEY_FAVORITES) { item, index ->
            val context = "$KEY_FAVORITES[$index]"
            FavoriteEntity(
                id = item.requiredString(FIELD_ID, context),
                contentSourceId = item.requiredString(FIELD_CONTENT_SOURCE_ID, context),
                targetType = item.requiredString(FIELD_TARGET_TYPE, context),
                targetId = item.requiredString(FIELD_TARGET_ID, context),
                createdAtEpochMillis = item.requiredTimestamp(FIELD_CREATED_AT, context, now),
            )
        }
        val notes = decodeArray(root, KEY_NOTES) { item, index ->
            val context = "$KEY_NOTES[$index]"
            UserNoteEntity(
                id = item.requiredString(FIELD_ID, context),
                contentSourceId = item.requiredString(FIELD_CONTENT_SOURCE_ID, context),
                targetType = item.requiredString(FIELD_TARGET_TYPE, context),
                targetId = item.requiredString(FIELD_TARGET_ID, context),
                body = item.requiredString(FIELD_BODY, context),
                createdAtEpochMillis = item.requiredTimestamp(FIELD_CREATED_AT, context, now),
                updatedAtEpochMillis = item.requiredTimestamp(FIELD_UPDATED_AT, context, now),
            )
        }
        val activities = decodeArray(root, KEY_ACTIVITIES) { item, index ->
            val context = "$KEY_ACTIVITIES[$index]"
            val completedAt = item.requiredTimestamp(FIELD_COMPLETED_AT, context, now)
            val localDate = item.requiredString(FIELD_LOCAL_DATE, context)
            val timeZoneId = item.requiredString(FIELD_TIME_ZONE_ID, context)
            validateLocalDate(localDate, completedAt, timeZoneId, context)
            ActivityCompletionEntity(
                id = item.requiredString(FIELD_ID, context),
                activityType = item.requiredString(FIELD_ACTIVITY_TYPE, context),
                activityRef = item.optionalString(FIELD_ACTIVITY_REF),
                completedAtUtcMillis = completedAt,
                localDate = localDate,
                timeZoneId = timeZoneId,
                idempotencyKey = item.requiredString(FIELD_IDEMPOTENCY_KEY, context),
            )
        }

        val preferences = root.optJSONObject(KEY_PREFERENCES)
            ?: throw BackupException.InvalidContent("Missing '$KEY_PREFERENCES' section")
        val themeMode = ThemeMode.entries.firstOrNull { it.name == preferences.optString(KEY_THEME_MODE) }
            ?: throw BackupException.InvalidContent("Unsupported theme mode in backup")

        validateUniqueness(readingProgress, bookmarks, favorites, notes, activities)

        return BackupPayload(
            readingProgress = readingProgress,
            bookmarks = bookmarks,
            favorites = favorites,
            notes = notes,
            activities = activities,
            themeMode = themeMode,
        )
    }

    private fun <T> decodeArray(
        root: JSONObject,
        key: String,
        decodeItem: (JSONObject, Int) -> T,
    ): List<T> {
        val array = root.optJSONArray(key)
            ?: throw BackupException.InvalidContent("Missing '$key' section")
        val items = ArrayList<T>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index)
                ?: throw BackupException.InvalidContent("$key[$index] is not an object")
            items += decodeItem(item, index)
        }
        return items
    }

    private fun validateUniqueness(
        readingProgress: List<ReadingProgressEntity>,
        bookmarks: List<BookmarkEntity>,
        favorites: List<FavoriteEntity>,
        notes: List<UserNoteEntity>,
        activities: List<ActivityCompletionEntity>,
    ) {
        readingProgress.map { it.id }.requireUnique("reading progress id")
        readingProgress.map { it.contentSourceId }.requireUnique("reading progress content source")
        bookmarks.map { it.id }.requireUnique("bookmark id")
        bookmarks.map { "${it.contentSourceId}|${it.locationType}|${it.locationId}" }
            .requireUnique("bookmark location")
        favorites.map { it.id }.requireUnique("favourite id")
        favorites.map { "${it.contentSourceId}|${it.targetType}|${it.targetId}" }
            .requireUnique("favourite target")
        notes.map { it.id }.requireUnique("note id")
        activities.map { it.id }.requireUnique("activity id")
        activities.map { it.idempotencyKey }.requireUnique("activity idempotency key")
    }

    private fun List<String>.requireUnique(what: String) {
        if (size != toSet().size) {
            throw BackupException.InvalidContent("Backup contains duplicate $what values")
        }
    }

    private fun validateLocalDate(
        localDate: String,
        completedAtUtcMillis: Long,
        timeZoneId: String,
        context: String,
    ) {
        val zone = try {
            ZoneId.of(timeZoneId)
        } catch (_: Exception) {
            throw BackupException.InvalidContent("$context: unsupported timeZoneId '$timeZoneId'")
        }
        val parsed = try {
            LocalDate.parse(localDate)
        } catch (_: Exception) {
            throw BackupException.InvalidContent("$context: localDate is not ISO-8601")
        }
        val expected = Instant.ofEpochMilli(completedAtUtcMillis).atZone(zone).toLocalDate()
        if (parsed != expected) {
            throw BackupException.InvalidContent(
                "$context: localDate does not match completedAtUtcMillis and timeZoneId",
            )
        }
    }

    private fun JSONObject.requiredString(key: String, context: String): String {
        val value = if (has(key) && !isNull(key)) optString(key, "") else ""
        if (value.isBlank()) {
            throw BackupException.InvalidContent("$context: '$key' is missing or blank")
        }
        return value
    }

    private fun JSONObject.optionalString(key: String): String? =
        if (has(key) && !isNull(key)) optString(key) else null

    private fun JSONObject.requiredTimestamp(key: String, context: String, now: Long): Long {
        if (!has(key) || isNull(key)) {
            throw BackupException.InvalidContent("$context: '$key' is missing")
        }
        val value = optLong(key, Long.MIN_VALUE)
        if (value == Long.MIN_VALUE) {
            throw BackupException.InvalidContent("$context: '$key' is not an integer")
        }
        if (value <= 0) {
            throw BackupException.InvalidContent("$context: '$key' must be a positive epoch value")
        }
        if (value > now + BackupFormat.MAX_FUTURE_SKEW_MILLIS) {
            throw BackupException.InvalidContent("$context: '$key' is in the future")
        }
        return value
    }
}
