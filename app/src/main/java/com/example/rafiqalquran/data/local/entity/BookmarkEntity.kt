package com.example.rafiqalquran.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A user bookmark. One row per content location; the same location cannot be bookmarked twice. */
@Entity(
    tableName = "bookmarks",
    indices = [
        Index(
            value = ["content_source_id", "location_type", "location_id"],
            unique = true,
        ),
    ],
)
data class BookmarkEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "content_source_id")
    val contentSourceId: String,
    @ColumnInfo(name = "location_type")
    val locationType: String,
    @ColumnInfo(name = "location_id")
    val locationId: String,
    @ColumnInfo(name = "label")
    val label: String? = null,
    @ColumnInfo(name = "created_at_epoch_millis")
    val createdAtEpochMillis: Long,
)
