package com.example.rafiqalquran.data.repository

import com.example.rafiqalquran.data.DataError
import com.example.rafiqalquran.data.DataResult
import com.example.rafiqalquran.data.local.dao.BookmarkDao
import com.example.rafiqalquran.data.local.entity.BookmarkEntity
import com.example.rafiqalquran.data.dataResultOf
import com.example.rafiqalquran.data.runDataCatching
import java.util.UUID
import kotlinx.coroutines.flow.Flow

interface BookmarkRepository {

    fun observeAll(): Flow<List<BookmarkEntity>>

    fun observeBySource(contentSourceId: String): Flow<List<BookmarkEntity>>

    /** Adds a bookmark. Returns a [DataError.Conflict] failure when the location is already bookmarked. */
    suspend fun add(
        contentSourceId: String,
        locationType: String,
        locationId: String,
        label: String? = null,
        createdAtEpochMillis: Long = System.currentTimeMillis(),
    ): DataResult<BookmarkEntity>

    suspend fun rename(id: String, label: String?): DataResult<Unit>

    suspend fun remove(id: String): DataResult<Unit>
}

class DefaultBookmarkRepository(
    private val dao: BookmarkDao,
) : BookmarkRepository {

    override fun observeAll(): Flow<List<BookmarkEntity>> = dao.observeAll()

    override fun observeBySource(contentSourceId: String): Flow<List<BookmarkEntity>> =
        dao.observeBySource(contentSourceId)

    override suspend fun add(
        contentSourceId: String,
        locationType: String,
        locationId: String,
        label: String?,
        createdAtEpochMillis: Long,
    ): DataResult<BookmarkEntity> {
        invalidSource(contentSourceId)?.let { return DataResult.Failure(it) }
        invalidLocation(locationType, locationId)?.let { return DataResult.Failure(it) }
        invalidTimestamp(createdAtEpochMillis)?.let { return DataResult.Failure(it) }

        val bookmark = BookmarkEntity(
            id = UUID.randomUUID().toString(),
            contentSourceId = contentSourceId,
            locationType = locationType,
            locationId = locationId,
            label = label,
            createdAtEpochMillis = createdAtEpochMillis,
        )
        return dataResultOf {
            if (dao.insertIfAbsent(bookmark)) {
                DataResult.Success(bookmark)
            } else {
                DataResult.Failure(
                    DataError.Conflict("Location $locationType/$locationId is already bookmarked"),
                )
            }
        }
    }

    override suspend fun rename(id: String, label: String?): DataResult<Unit> =
        runDataCatching {
            val existing = dao.getById(id)
                ?: throw NoSuchElementException("Bookmark $id does not exist")
            dao.update(existing.copy(label = label))
        }

    override suspend fun remove(id: String): DataResult<Unit> =
        runDataCatching { dao.deleteById(id) }
}
