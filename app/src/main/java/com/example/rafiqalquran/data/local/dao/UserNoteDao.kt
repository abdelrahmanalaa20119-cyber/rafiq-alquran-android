package com.example.rafiqalquran.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.rafiqalquran.data.local.entity.UserNoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserNoteDao {

    @Query("SELECT * FROM user_notes ORDER BY updated_at_epoch_millis DESC")
    fun observeAll(): Flow<List<UserNoteEntity>>

    @Query(
        "SELECT * FROM user_notes WHERE content_source_id = :contentSourceId " +
            "AND target_type = :targetType AND target_id = :targetId " +
            "ORDER BY created_at_epoch_millis ASC",
    )
    fun observeByTarget(
        contentSourceId: String,
        targetType: String,
        targetId: String,
    ): Flow<List<UserNoteEntity>>

    @Query("SELECT * FROM user_notes WHERE id = :id")
    suspend fun getById(id: String): UserNoteEntity?

    @Query("SELECT * FROM user_notes")
    suspend fun getAll(): List<UserNoteEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(note: UserNoteEntity)

    @Update
    suspend fun update(note: UserNoteEntity)

    @Query("DELETE FROM user_notes WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("DELETE FROM user_notes")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(notes: List<UserNoteEntity>)
}
