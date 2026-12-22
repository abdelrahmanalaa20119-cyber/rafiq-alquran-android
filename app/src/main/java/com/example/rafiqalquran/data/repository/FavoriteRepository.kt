package com.example.rafiqalquran.data.repository

import com.example.rafiqalquran.data.DataError
import com.example.rafiqalquran.data.DataResult
import com.example.rafiqalquran.data.dataResultOf
import com.example.rafiqalquran.data.local.dao.FavoriteDao
import com.example.rafiqalquran.data.local.entity.FavoriteEntity
import com.example.rafiqalquran.data.runDataCatching
import java.util.UUID
import kotlinx.coroutines.flow.Flow

interface FavoriteRepository {

    fun observeAll(): Flow<List<FavoriteEntity>>

    fun observeBySource(contentSourceId: String): Flow<List<FavoriteEntity>>

    /** Adds a favourite. Returns a [DataError.Conflict] failure when the target is already a favourite. */
    suspend fun add(
        contentSourceId: String,
        targetType: String,
        targetId: String,
        createdAtEpochMillis: Long = System.currentTimeMillis(),
    ): DataResult<FavoriteEntity>

    suspend fun remove(id: String): DataResult<Unit>
}

class DefaultFavoriteRepository(
    private val dao: FavoriteDao,
) : FavoriteRepository {

    override fun observeAll(): Flow<List<FavoriteEntity>> = dao.observeAll()

    override fun observeBySource(contentSourceId: String): Flow<List<FavoriteEntity>> =
        dao.observeBySource(contentSourceId)

    override suspend fun add(
        contentSourceId: String,
        targetType: String,
        targetId: String,
        createdAtEpochMillis: Long,
    ): DataResult<FavoriteEntity> {
        invalidSource(contentSourceId)?.let { return DataResult.Failure(it) }
        invalidTarget(targetType, targetId)?.let { return DataResult.Failure(it) }
        invalidTimestamp(createdAtEpochMillis)?.let { return DataResult.Failure(it) }

        val favorite = FavoriteEntity(
            id = UUID.randomUUID().toString(),
            contentSourceId = contentSourceId,
            targetType = targetType,
            targetId = targetId,
            createdAtEpochMillis = createdAtEpochMillis,
        )
        return dataResultOf {
            if (dao.insertIfAbsent(favorite)) {
                DataResult.Success(favorite)
            } else {
                DataResult.Failure(
                    DataError.Conflict("Target $targetType/$targetId is already a favourite"),
                )
            }
        }
    }

    override suspend fun remove(id: String): DataResult<Unit> =
        runDataCatching { dao.deleteById(id) }
}
