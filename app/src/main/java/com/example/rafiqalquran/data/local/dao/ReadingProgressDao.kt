package com.example.rafiqalquran.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.rafiqalquran.data.local.entity.ReadingProgressEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingProgressDao {

    @Query("SELECT * FROM reading_progress WHERE content_source_id = :contentSourceId")
    fun observeBySource(contentSourceId: String): Flow<ReadingProgressEntity?>

    @Query("SELECT * FROM reading_progress ORDER BY updated_at_epoch_millis DESC")
    fun observeAll(): Flow<List<ReadingProgressEntity>>

    @Query("SELECT * FROM reading_progress WHERE content_source_id = :contentSourceId")
    suspend fun getBySource(contentSourceId: String): ReadingProgressEntity?

    @Query("SELECT * FROM reading_progress")
    suspend fun getAll(): List<ReadingProgressEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(progress: ReadingProgressEntity)

    @Update
    suspend fun update(progress: ReadingProgressEntity)

    @Query("DELETE FROM reading_progress WHERE content_source_id = :contentSourceId")
    suspend fun deleteBySource(contentSourceId: String)

    @Query("DELETE FROM reading_progress")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(entries: List<ReadingProgressEntity>)

    /**
     * Keeps exactly one row per content source: the existing row keeps its identity and only the
     * location and timestamp are replaced.
     */
    @Transaction
    suspend fun upsert(progress: ReadingProgressEntity): ReadingProgressEntity {
        val existing = getBySource(progress.contentSourceId)
        return if (existing == null) {
            insert(progress)
            progress
        } else {
            val merged = progress.copy(id = existing.id)
            update(merged)
            merged
        }
    }
}
