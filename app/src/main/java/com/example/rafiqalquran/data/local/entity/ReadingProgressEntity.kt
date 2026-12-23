package com.example.rafiqalquran.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Current reading position for one content source.
 *
 * [contentSourceId], [locationType] and [locationId] are opaque values supplied by whoever
 * produces the content: no Quran edition, surah, ayah or page numbering is assumed here.
 */
@Entity(
    tableName = "reading_progress",
    indices = [Index(value = ["content_source_id"], unique = true)],
)
data class ReadingProgressEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "content_source_id")
    val contentSourceId: String,
    @ColumnInfo(name = "location_type")
    val locationType: String,
    @ColumnInfo(name = "location_id")
    val locationId: String,
    @ColumnInfo(name = "updated_at_epoch_millis")
    val updatedAtEpochMillis: Long,
)
