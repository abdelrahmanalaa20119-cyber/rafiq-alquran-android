package com.example.rafiqalquran.data.backup

import androidx.room.withTransaction
import com.example.rafiqalquran.data.DataError
import com.example.rafiqalquran.data.DataResult
import com.example.rafiqalquran.data.local.RafiqDatabase
import com.example.rafiqalquran.data.preferences.SettingsRepository
import com.example.rafiqalquran.data.preferences.ThemeMode
import com.example.rafiqalquran.data.runDataCatching
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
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
 * Restores a backup over the current user data.
 *
 * Order of operations: the whole file is read and validated, then the caller must confirm, then the
 * current data is snapshotted to the [RestoreJournal], then Room is replaced in one transaction and
 * DataStore settings are written. Any failure after the snapshot triggers a rollback from it; a
 * crash leaves the journal behind so [recoverIfNeeded] can finish the rollback on next start.
 */
class BackupRestorer(
    private val database: RafiqDatabase,
    private val settingsRepository: SettingsRepository,
    private val journal: RestoreJournal,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    suspend fun restore(
        backupBytes: ByteArray,
        password: CharArray,
        confirmed: Boolean,
    ): DataResult<RestoreSummary> = withContext(Dispatchers.IO) {
        if (password.isEmpty()) {
            return@withContext DataResult.Failure(
                DataError.Validation("Backup passphrase must not be empty"),
            )
        }

        val payload = try {
            readPayload(backupBytes, password)
        } catch (error: BackupException) {
            return@withContext DataResult.Failure(error.toDataError())
        }

        if (!confirmed) {
            return@withContext DataResult.Failure(
                DataError.ConfirmationRequired(
                    "Restoring a backup replaces all local user data and must be confirmed",
                ),
            )
        }

        val snapshot = try {
            captureSnapshot()
        } catch (error: Exception) {
            return@withContext DataResult.Failure(DataError.Storage(error))
        }

        try {
            journal.save(snapshot)
        } catch (error: Exception) {
            return@withContext DataResult.Failure(DataError.Storage(error))
        }

        try {
            replaceAll(payload)
            journal.clear()
            DataResult.Success(payload.toSummary())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            val rolledBack = runCatching { replaceAll(snapshot.payload) }.isSuccess
            if (rolledBack) {
                journal.clear()
            }
            DataResult.Failure(DataError.Storage(error))
        }
    }

    /** Completes an interrupted restore, if one was left behind. Returns true when it rolled back. */
    suspend fun recoverIfNeeded(): DataResult<Boolean> = withContext(Dispatchers.IO) {
        val snapshot = try {
            journal.read(clock())
        } catch (error: BackupException) {
            return@withContext DataResult.Failure(error.toDataError())
        } ?: return@withContext DataResult.Success(false)

        runDataCatching {
            replaceAll(snapshot.payload)
            journal.clear()
            true
        }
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

        when (val result = settingsRepository.setThemeMode(payload.themeMode)) {
            is DataResult.Failure -> throw result.error
            is DataResult.Success -> Unit
        }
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
