package com.example.rafiqalquran.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.rafiqalquran.data.local.entity.FavoriteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {

    @Query("SELECT * FROM favorites ORDER BY created_at_epoch_millis DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Query(
        "SELECT * FROM favorites WHERE content_source_id = :contentSourceId " +
            "ORDER BY created_at_epoch_millis DESC",
    )
    fun observeBySource(contentSourceId: String): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites WHERE id = :id")
    suspend fun getById(id: String): FavoriteEntity?

    @Query(
        "SELECT * FROM favorites WHERE content_source_id = :contentSourceId " +
            "AND target_type = :targetType AND target_id = :targetId",
    )
    suspend fun getByTarget(
        contentSourceId: String,
        targetType: String,
        targetId: String,
    ): FavoriteEntity?

    @Query("SELECT * FROM favorites")
    suspend fun getAll(): List<FavoriteEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query(
        "DELETE FROM favorites WHERE content_source_id = :contentSourceId " +
            "AND target_type = :targetType AND target_id = :targetId",
    )
    suspend fun deleteByTarget(
        contentSourceId: String,
        targetType: String,
        targetId: String,
    ): Int

    @Query("DELETE FROM favorites")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(favorites: List<FavoriteEntity>)

    /** Returns false when the target is already a favourite. */
    @Transaction
    suspend fun insertIfAbsent(favorite: FavoriteEntity): Boolean {
        if (getByTarget(favorite.contentSourceId, favorite.targetType, favorite.targetId) != null) {
            return false
        }
        insert(favorite)
        return true
    }
}
