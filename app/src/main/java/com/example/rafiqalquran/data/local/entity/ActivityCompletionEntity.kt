package com.example.rafiqalquran.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A record of one activity the user explicitly completed.
 *
 * Rows are append-only evidence: [completedAtUtcMillis] is the real completion instant and
 * must never be rewritten, and no reward, streak or merit value is derived here. The unique
 * [idempotencyKey] makes repeated writes of the same completion a no-op.
 */
@Entity(
    tableName = "activity_completion",
    indices = [
        Index(value = ["idempotency_key"], unique = true),
        Index(value = ["local_date"]),
    ],
)
data class ActivityCompletionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "activity_type")
    val activityType: String,
    @ColumnInfo(name = "activity_ref")
    val activityRef: String? = null,
    @ColumnInfo(name = "completed_at_utc_millis")
    val completedAtUtcMillis: Long,
    /** Local calendar date of the completion in ISO-8601 form, e.g. `2026-12-21`. */
    @ColumnInfo(name = "local_date")
    val localDate: String,
    @ColumnInfo(name = "time_zone_id")
    val timeZoneId: String,
    @ColumnInfo(name = "idempotency_key")
    val idempotencyKey: String,
)
