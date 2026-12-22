package com.example.rafiqalquran.data.repository

import com.example.rafiqalquran.data.DataError
import com.example.rafiqalquran.data.DataResult
import com.example.rafiqalquran.data.local.dao.ActivityCompletionDao
import com.example.rafiqalquran.data.local.entity.ActivityCompletionEntity
import com.example.rafiqalquran.data.runDataCatching
import java.time.Instant
import java.time.ZoneId
import java.util.TimeZone
import java.util.UUID
import kotlinx.coroutines.flow.Flow

/** Outcome of recording an activity: [inserted] is false when the idempotency key already existed. */
data class ActivityRecordOutcome(
    val event: ActivityCompletionEntity,
    val inserted: Boolean,
)

interface ActivityCompletionRepository {

    fun observeAll(): Flow<List<ActivityCompletionEntity>>

    fun observeCompletedDates(): Flow<List<String>>

    /**
     * Records an activity the user explicitly completed.
     *
     * Callers must pass a stable [idempotencyKey] per real completion so retries cannot create a
     * second row. Nothing here derives streaks, rewards or merit values.
     */
    suspend fun record(
        activityType: String,
        idempotencyKey: String,
        activityRef: String? = null,
        completedAtUtcMillis: Long = System.currentTimeMillis(),
        timeZoneId: String = TimeZone.getDefault().id,
    ): DataResult<ActivityRecordOutcome>
}

class DefaultActivityCompletionRepository(
    private val dao: ActivityCompletionDao,
) : ActivityCompletionRepository {

    override fun observeAll(): Flow<List<ActivityCompletionEntity>> = dao.observeAll()

    override fun observeCompletedDates(): Flow<List<String>> = dao.observeCompletedDates()

    override suspend fun record(
        activityType: String,
        idempotencyKey: String,
        activityRef: String?,
        completedAtUtcMillis: Long,
        timeZoneId: String,
    ): DataResult<ActivityRecordOutcome> {
        if (activityType.isBlank()) {
            return DataResult.Failure(DataError.Validation("activityType must not be blank"))
        }
        if (idempotencyKey.isBlank()) {
            return DataResult.Failure(DataError.Validation("idempotencyKey must not be blank"))
        }
        invalidTimestamp(completedAtUtcMillis)?.let { return DataResult.Failure(it) }

        val zone = try {
            ZoneId.of(timeZoneId)
        } catch (_: Exception) {
            return DataResult.Failure(
                DataError.Validation("Unsupported time zone id: $timeZoneId"),
            )
        }
        val localDate = Instant.ofEpochMilli(completedAtUtcMillis).atZone(zone).toLocalDate()

        val event = ActivityCompletionEntity(
            id = UUID.randomUUID().toString(),
            activityType = activityType,
            activityRef = activityRef,
            completedAtUtcMillis = completedAtUtcMillis,
            localDate = localDate.toString(),
            timeZoneId = zone.id,
            idempotencyKey = idempotencyKey,
        )

        return runDataCatching {
            val rowId = dao.insertIgnoringDuplicate(event)
            ActivityRecordOutcome(event = event, inserted = rowId != -1L)
        }
    }
}
