package com.example.rafiqalquran.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.rafiqalquran.data.local.entity.ActivityCompletionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityCompletionDao {

    @Query("SELECT * FROM activity_completion ORDER BY completed_at_utc_millis DESC")
    fun observeAll(): Flow<List<ActivityCompletionEntity>>

    @Query("SELECT DISTINCT local_date FROM activity_completion ORDER BY local_date DESC")
    fun observeCompletedDates(): Flow<List<String>>

    @Query(
        "SELECT * FROM activity_completion WHERE local_date BETWEEN :fromDate AND :toDate " +
            "ORDER BY completed_at_utc_millis ASC",
    )
    fun observeBetweenDates(
        fromDate: String,
        toDate: String,
    ): Flow<List<ActivityCompletionEntity>>

    @Query("SELECT * FROM activity_completion")
    suspend fun getAll(): List<ActivityCompletionEntity>

    @Query("SELECT COUNT(*) FROM activity_completion")
    suspend fun count(): Int

    /**
     * Returns the new row id, or -1 when an event with the same [ActivityCompletionEntity.idempotencyKey]
     * already exists. Existing rows are never overwritten.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoringDuplicate(event: ActivityCompletionEntity): Long

    @Query("DELETE FROM activity_completion WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("DELETE FROM activity_completion")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(events: List<ActivityCompletionEntity>)
}
