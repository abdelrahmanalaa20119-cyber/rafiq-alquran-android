package com.example.rafiqalquran.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A user favourite. One row per target; favouriting the same target twice is rejected. */
@Entity(
    tableName = "favorites",
    indices = [
        Index(
            value = ["content_source_id", "target_type", "target_id"],
            unique = true,
        ),
    ],
)
data class FavoriteEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "content_source_id")
    val contentSourceId: String,
    @ColumnInfo(name = "target_type")
    val targetType: String,
    @ColumnInfo(name = "target_id")
    val targetId: String,
    @ColumnInfo(name = "created_at_epoch_millis")
    val createdAtEpochMillis: Long,
)
