package com.example.rafiqalquran.data.repository

import com.example.rafiqalquran.data.DataError
import com.example.rafiqalquran.data.DataResult
import com.example.rafiqalquran.data.local.dao.UserNoteDao
import com.example.rafiqalquran.data.local.entity.UserNoteEntity
import com.example.rafiqalquran.data.runDataCatching
import java.util.UUID
import kotlinx.coroutines.flow.Flow

interface UserNoteRepository {

    fun observeAll(): Flow<List<UserNoteEntity>>

    fun observeByTarget(
        contentSourceId: String,
        targetType: String,
        targetId: String,
    ): Flow<List<UserNoteEntity>>

    suspend fun add(
        contentSourceId: String,
        targetType: String,
        targetId: String,
        body: String,
        createdAtEpochMillis: Long = System.currentTimeMillis(),
    ): DataResult<UserNoteEntity>

    suspend fun update(
        id: String,
        body: String,
        updatedAtEpochMillis: Long = System.currentTimeMillis(),
    ): DataResult<UserNoteEntity>

    suspend fun remove(id: String): DataResult<Unit>
}

class DefaultUserNoteRepository(
    private val dao: UserNoteDao,
) : UserNoteRepository {

    override fun observeAll(): Flow<List<UserNoteEntity>> = dao.observeAll()

    override fun observeByTarget(
        contentSourceId: String,
        targetType: String,
        targetId: String,
    ): Flow<List<UserNoteEntity>> = dao.observeByTarget(contentSourceId, targetType, targetId)

    override suspend fun add(
        contentSourceId: String,
        targetType: String,
        targetId: String,
        body: String,
        createdAtEpochMillis: Long,
    ): DataResult<UserNoteEntity> {
        invalidSource(contentSourceId)?.let { return DataResult.Failure(it) }
        invalidTarget(targetType, targetId)?.let { return DataResult.Failure(it) }
        invalidTimestamp(createdAtEpochMillis)?.let { return DataResult.Failure(it) }
        if (body.isBlank()) {
            return DataResult.Failure(DataError.Validation("Note body must not be blank"))
        }

        val note = UserNoteEntity(
            id = UUID.randomUUID().toString(),
            contentSourceId = contentSourceId,
            targetType = targetType,
            targetId = targetId,
            body = body,
            createdAtEpochMillis = createdAtEpochMillis,
            updatedAtEpochMillis = createdAtEpochMillis,
        )
        return runDataCatching {
            dao.insert(note)
            note
        }
    }

    override suspend fun update(
        id: String,
        body: String,
        updatedAtEpochMillis: Long,
    ): DataResult<UserNoteEntity> {
        if (body.isBlank()) {
            return DataResult.Failure(
                DataError.Validation("Note body must not be blank"),
            )
        }
        invalidTimestamp(updatedAtEpochMillis)?.let { return DataResult.Failure(it) }

        return runDataCatching {
            val existing = dao.getById(id)
                ?: throw NoSuchElementException("Note $id does not exist")
            val updated = existing.copy(
                body = body,
                updatedAtEpochMillis = updatedAtEpochMillis,
            )
            dao.update(updated)
            updated
        }
    }

    override suspend fun remove(id: String): DataResult<Unit> =
        runDataCatching { dao.deleteById(id) }
}
