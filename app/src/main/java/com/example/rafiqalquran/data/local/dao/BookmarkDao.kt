package com.example.rafiqalquran.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.rafiqalquran.data.local.entity.BookmarkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {

    @Query("SELECT * FROM bookmarks ORDER BY created_at_epoch_millis DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query(
        "SELECT * FROM bookmarks WHERE content_source_id = :contentSourceId " +
            "ORDER BY created_at_epoch_millis DESC",
    )
    fun observeBySource(contentSourceId: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE id = :id")
    suspend fun getById(id: String): BookmarkEntity?

    @Query(
        "SELECT * FROM bookmarks WHERE content_source_id = :contentSourceId " +
            "AND location_type = :locationType AND location_id = :locationId",
    )
    suspend fun getByLocation(
        contentSourceId: String,
        locationType: String,
        locationId: String,
    ): BookmarkEntity?

    @Query("SELECT * FROM bookmarks")
    suspend fun getAll(): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(bookmark: BookmarkEntity)

    @Update
    suspend fun update(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query(
        "DELETE FROM bookmarks WHERE content_source_id = :contentSourceId " +
            "AND location_type = :locationType AND location_id = :locationId",
    )
    suspend fun deleteByLocation(
        contentSourceId: String,
        locationType: String,
        locationId: String,
    ): Int

    @Query("DELETE FROM bookmarks")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(bookmarks: List<BookmarkEntity>)

    /** Returns false when the location is already bookmarked, leaving the stored row untouched. */
    @Transaction
    suspend fun insertIfAbsent(bookmark: BookmarkEntity): Boolean {
        if (getByLocation(bookmark.contentSourceId, bookmark.locationType, bookmark.locationId) != null) {
            return false
        }
        insert(bookmark)
        return true
    }
}
