package com.example.rafiqalquran.data.backup

import androidx.room.withTransaction
import com.example.rafiqalquran.data.DataError
import com.example.rafiqalquran.data.DataResult
import com.example.rafiqalquran.data.local.RafiqDatabase
import com.example.rafiqalquran.data.preferences.SettingsRepository
import com.example.rafiqalquran.data.preferences.ThemeMode
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

data class RestoreSummary(
    val readingProgress: Int,
    val bookmarks: Int,
    val favorites: Int,
    val notes: Int,
    val activities: Int,
    val themeMode: ThemeMode,
)

/**
 * Failure-injection points.
 *
 * A restore that dies at any of these points must leave either the previous data or a journal that
 * the next start can finish, so tests need to interrupt it exactly there.
 */
class RestoreHooks(
    val afterJournalSaved: () -> Unit = {},
    val afterDatabaseReplaced: () -> Unit = {},
    val afterSettingsUpdated: () -> Unit = {},
    val beforeJournalCleared: () -> Unit = {},
) {
    companion object {
        val None = RestoreHooks()
    }
}

/** The recovery operations the startup gate needs. */
interface PendingRecovery {

    /** True when a journal from an unfinished restore is present. */
    suspend fun hasPendingRecovery(): Boolean

    /** Finishes an interrupted restore. Returns true when a journal was actually recovered. */
    suspend fun recoverIfNeeded(): DataResult<Boolean>
}

/**
 * Restores a backup over the current user data.
 *
 * Order of operations: the whole file is read and validated, then the caller must confirm, then the
 * current data is snapshotted to the [RestoreJournalStore], then Room is replaced in one transaction
 * and DataStore settings are written, and only then is the journal removed.
 *
 * Any failure or cancellation after the first mutation rolls back from the snapshot with
 * [NonCancellable], so a cancelled restore cannot leave half-replaced data behind. If the rollback
 * itself fails, the journal is kept and [recoverIfNeeded] finishes the job on the next start.
 * Restores are serialised: a second caller gets a conflict instead of interleaving writes.
 */
class BackupRestorer(
    private val database: RafiqDatabase,
    private val settingsRepository: SettingsRepository,
    private val journal: RestoreJournalStore,
    private val clock: () -> Long = System::currentTimeMillis,
    private val hooks: RestoreHooks = RestoreHooks.None,
) : PendingRecovery {

    private val restoreLock = Mutex()

    suspend fun restore(
        backupBytes: ByteArray,
        password: CharArray,
        confirmed: Boolean,
    ): DataResult<RestoreSummary> = withContext(Dispatchers.IO) {
        if (!restoreLock.tryLock()) {
            return@withContext DataResult.Failure(
                DataError.Conflict("A restore is already running"),
            )
        }
        try {
            performRestore(backupBytes, password, confirmed)
        } finally {
            restoreLock.unlock()
        }
    }

    override suspend fun hasPendingRecovery(): Boolean = withContext(Dispatchers.IO) {
        journal.exists()
    }

    /**
     * Completes an interrupted restore.
     *
     * Runs as [NonCancellable]: once the previous data starts being written back, letting a screen
     * teardown cancel it halfway would be worse than finishing it.
     */
    override suspend fun recoverIfNeeded(): DataResult<Boolean> =
        withContext(Dispatchers.IO + NonCancellable) {
            if (!restoreLock.tryLock()) {
                return@withContext DataResult.Failure(
                    DataError.Conflict("A restore is already running"),
                )
            }
            try {
                val snapshot = try {
                    journal.read(clock())
                } catch (error: JournalKeyException) {
                    return@withContext DataResult.Failure(
                        DataError.JournalUnreadable(
                            "The restore journal key is unavailable, so a pending restore cannot " +
                                "be completed",
                            error,
                        ),
                    )
                } catch (error: JournalContentException) {
                    return@withContext DataResult.Failure(
                        DataError.JournalUnreadable(
                            "The restore journal cannot be read, so a pending restore cannot be " +
                                "completed",
                            error,
                        ),
                    )
                } ?: return@withContext DataResult.Success(false)

                try {
                    replaceAll(snapshot.payload)
                } catch (cancellation: CancellationException) {
                    // Recovery itself runs NonCancellable, so this can only come from a collaborator
                    // cancelling its own work. Report it as cancellation, not as a storage failure.
                    throw cancellation
                } catch (error: Exception) {
                    // The journal stays: the next start retries instead of continuing on mixed data.
                    return@withContext DataResult.Failure(DataError.Storage(error))
                }

                try {
                    journal.clear()
                } catch (error: Exception) {
                    // Data is consistent, but the journal still marks an unresolved restore, so this
                    // is not a success.
                    return@withContext DataResult.Failure(DataError.Storage(error))
                }
                DataResult.Success(true)
            } finally {
                restoreLock.unlock()
            }
        }

    private suspend fun performRestore(
        backupBytes: ByteArray,
        password: CharArray,
        confirmed: Boolean,
    ): DataResult<RestoreSummary> {
        if (password.isEmpty()) {
            return DataResult.Failure(DataError.Validation("Backup passphrase must not be empty"))
        }

        val payload = try {
            readPayload(backupBytes, password)
        } catch (error: BackupException) {
            return DataResult.Failure(error.toDataError())
        }

        if (!confirmed) {
            return DataResult.Failure(
                DataError.ConfirmationRequired(
                    "Restoring a backup replaces all local user data and must be confirmed",
                ),
            )
        }

        val snapshot = try {
            captureSnapshot()
        } catch (cancellation: CancellationException) {
            // Capturing the snapshot is suspendable, so a cancelled restore must reach the caller as
            // cancellation instead of being reported as a storage failure. Nothing has been written
            // yet: no journal exists and no user data has been touched, so there is nothing to undo.
            throw cancellation
        } catch (error: Exception) {
            return DataResult.Failure(DataError.Storage(error))
        }

        try {
            journal.save(snapshot)
        } catch (error: Exception) {
            return DataResult.Failure(DataError.Storage(error))
        }

        try {
            // Failures from here on must roll back, so the hook that simulates an interruption
            // right after the journal is written lives inside the guarded block.
            hooks.afterJournalSaved()
            replaceAll(payload)
            hooks.beforeJournalCleared()
            journal.clear()
        } catch (cancellation: CancellationException) {
            rollback(snapshot)
            throw cancellation
        } catch (error: Exception) {
            rollback(snapshot)
            return DataResult.Failure(DataError.Storage(error))
        }

        return DataResult.Success(payload.toSummary())
    }

    /**
     * Puts the pre-restore snapshot back.
     *
     * Returns true when the data is back to the snapshot. The journal is removed only in that case;
     * otherwise it survives so the next start can finish the rollback.
     */
    private suspend fun rollback(snapshot: RestoreSnapshot): Boolean =
        withContext(NonCancellable) {
            // Deliberately broad: this runs under NonCancellable, and any interruption here means
            // the data is not known to be back to the snapshot, so the journal must be kept.
            val restored = try {
                replaceAll(snapshot.payload)
                true
            } catch (error: Exception) {
                false
            }
            if (restored) {
                try {
                    journal.clear()
                } catch (error: Exception) {
                    // Re-applying the same snapshot on the next start is idempotent, so leaving the
                    // journal behind is safe and keeps the interruption visible.
                }
            }
            restored
        }

    private suspend fun captureSnapshot(): RestoreSnapshot = RestoreSnapshot(
        payload = BackupPayload(
            readingProgress = database.readingProgressDao().getAll(),
            bookmarks = database.bookmarkDao().getAll(),
            favorites = database.favoriteDao().getAll(),
            notes = database.userNoteDao().getAll(),
            activities = database.activityCompletionDao().getAll(),
            themeMode = settingsRepository.settings.first().themeMode,
        ),
        capturedAtEpochMillis = clock(),
    )

    private suspend fun replaceAll(payload: BackupPayload) {
        database.withTransaction {
            database.readingProgressDao().deleteAll()
            database.bookmarkDao().deleteAll()
            database.favoriteDao().deleteAll()
            database.userNoteDao().deleteAll()
            database.activityCompletionDao().deleteAll()

            database.readingProgressDao().insertAll(payload.readingProgress)
            database.bookmarkDao().insertAll(payload.bookmarks)
            database.favoriteDao().insertAll(payload.favorites)
            database.userNoteDao().insertAll(payload.notes)
            database.activityCompletionDao().insertAll(payload.activities)
        }

        hooks.afterDatabaseReplaced()

        when (val result = settingsRepository.setThemeMode(payload.themeMode)) {
            is DataResult.Failure -> throw result.error
            is DataResult.Success -> Unit
        }

        hooks.afterSettingsUpdated()
    }

    private fun readPayload(bytes: ByteArray, password: CharArray): BackupPayload {
        val parsed = BackupEnvelope.parse(bytes)
        val header = parsed.header

        if (header.formatId != BackupFormat.FORMAT_ID) {
            throw BackupException.Malformed("File is not a Rafiq Al-Quran backup")
        }
        if (header.formatVersion > BackupFormat.FORMAT_VERSION) {
            throw BackupException.UnsupportedVersion(
                "Backup format version ${header.formatVersion} is newer than this app supports " +
                    "(${BackupFormat.FORMAT_VERSION})",
            )
        }
        if (header.formatVersion < 1) {
            throw BackupException.Malformed("Invalid backup format version ${header.formatVersion}")
        }
        if (header.kdfAlgorithm != BackupFormat.KDF_ALGORITHM) {
            throw BackupException.UnsupportedVersion(
                "Unsupported key derivation: ${header.kdfAlgorithm}",
            )
        }
        if (header.cipherAlgorithm != BackupFormat.CIPHER_ALGORITHM) {
            throw BackupException.UnsupportedVersion("Unsupported cipher: ${header.cipherAlgorithm}")
        }
        // Bounded before any key derivation: an absurd work factor is a denial-of-service vector.
        if (header.kdfIterations !in
            BackupFormat.KDF_MIN_ITERATIONS..BackupFormat.KDF_MAX_ITERATIONS
        ) {
            throw BackupException.UnsupportedVersion(
                "Unsupported key derivation iteration count ${header.kdfIterations}",
            )
        }
        if (header.salt.size != BackupFormat.KDF_SALT_BYTES) {
            throw BackupException.Malformed("Backup salt has an invalid length")
        }
        if (header.nonce.size != BackupFormat.GCM_NONCE_BYTES) {
            throw BackupException.Malformed("Backup nonce has an invalid length")
        }

        val plaintext = BackupCrypto.decrypt(
            ciphertext = parsed.ciphertext,
            password = password,
            salt = header.salt,
            nonce = header.nonce,
            iterations = header.kdfIterations,
            associatedData = parsed.authenticatedPrefix,
        )
        return BackupJson.decode(String(plaintext, Charsets.UTF_8), clock())
    }

    private fun BackupPayload.toSummary(): RestoreSummary = RestoreSummary(
        readingProgress = readingProgress.size,
        bookmarks = bookmarks.size,
        favorites = favorites.size,
        notes = notes.size,
        activities = activities.size,
        themeMode = themeMode,
    )

    private fun BackupException.toDataError(): DataError = when (this) {
        is BackupException.UnsupportedVersion ->
            DataError.Unsupported(message ?: "Unsupported backup")
        is BackupException.Authentication ->
            DataError.Crypto(message ?: "Backup authentication failed", this)
        is BackupException.Malformed, is BackupException.InvalidContent ->
            DataError.Validation(message ?: "Invalid backup")
    }
}
