package com.example.rafiqalquran.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A note written by the user. Several notes may target the same location, so the target
 * columns are indexed but not unique.
 */
@Entity(
    tableName = "user_notes",
    indices = [
        Index(value = ["content_source_id", "target_type", "target_id"]),
    ],
)
data class UserNoteEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "content_source_id")
    val contentSourceId: String,
    @ColumnInfo(name = "target_type")
    val targetType: String,
    @ColumnInfo(name = "target_id")
    val targetId: String,
    @ColumnInfo(name = "body")
    val body: String,
    @ColumnInfo(name = "created_at_epoch_millis")
    val createdAtEpochMillis: Long,
    @ColumnInfo(name = "updated_at_epoch_millis")
    val updatedAtEpochMillis: Long,
)
