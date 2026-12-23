package com.example.rafiqalquran.data.repository

import com.example.rafiqalquran.data.DataResult
import com.example.rafiqalquran.data.local.dao.ReadingProgressDao
import com.example.rafiqalquran.data.local.entity.ReadingProgressEntity
import com.example.rafiqalquran.data.runDataCatching
import java.util.UUID
import kotlinx.coroutines.flow.Flow

interface ReadingProgressRepository {

    fun observe(contentSourceId: String): Flow<ReadingProgressEntity?>

    fun observeAll(): Flow<List<ReadingProgressEntity>>

    /** Stores the current position for [contentSourceId], replacing any previous position. */
    suspend fun save(
        contentSourceId: String,
        locationType: String,
        locationId: String,
        updatedAtEpochMillis: Long = System.currentTimeMillis(),
    ): DataResult<ReadingProgressEntity>

    suspend fun clear(contentSourceId: String): DataResult<Unit>
}

class DefaultReadingProgressRepository(
    private val dao: ReadingProgressDao,
) : ReadingProgressRepository {

    override fun observe(contentSourceId: String): Flow<ReadingProgressEntity?> =
        dao.observeBySource(contentSourceId)

    override fun observeAll(): Flow<List<ReadingProgressEntity>> = dao.observeAll()

    override suspend fun save(
        contentSourceId: String,
        locationType: String,
        locationId: String,
        updatedAtEpochMillis: Long,
    ): DataResult<ReadingProgressEntity> {
        invalidSource(contentSourceId)?.let { return DataResult.Failure(it) }
        invalidLocation(locationType, locationId)?.let { return DataResult.Failure(it) }
        invalidTimestamp(updatedAtEpochMillis)?.let { return DataResult.Failure(it) }
        return runDataCatching {
            dao.upsert(
                ReadingProgressEntity(
                    id = UUID.randomUUID().toString(),
                    contentSourceId = contentSourceId,
                    locationType = locationType,
                    locationId = locationId,
                    updatedAtEpochMillis = updatedAtEpochMillis,
                ),
            )
        }
    }

    override suspend fun clear(contentSourceId: String): DataResult<Unit> =
        runDataCatching { dao.deleteBySource(contentSourceId) }
}
