package com.example.rafiqalquran.data.backup

import android.content.ContentResolver
import android.net.Uri
import com.example.rafiqalquran.data.DataError
import com.example.rafiqalquran.data.DataResult
import com.example.rafiqalquran.data.local.RafiqDatabase
import com.example.rafiqalquran.data.preferences.SettingsRepository
import com.example.rafiqalquran.data.runDataCatching
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Produces encrypted backups of user-owned data.
 *
 * [export] writes to a destination chosen by the user through the Storage Access Framework, so the
 * app never needs broad storage permissions. [createBackup] exposes the same bytes for callers that
 * already hold a destination (and for tests).
 */
class BackupExporter(
    private val database: RafiqDatabase,
    private val settingsRepository: SettingsRepository,
    private val appVersionName: String,
    private val appVersionCode: Long,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    suspend fun createBackup(password: CharArray): DataResult<ByteArray> {
        if (password.size < BackupFormat.MIN_PASSWORD_LENGTH) {
            return DataResult.Failure(
                DataError.Validation(
                    "Backup passphrase must be at least ${BackupFormat.MIN_PASSWORD_LENGTH} characters",
                ),
            )
        }
        return withContext(Dispatchers.IO) {
            runDataCatching { encode(password) }
        }
    }

    suspend fun export(
        resolver: ContentResolver,
        destination: Uri,
        password: CharArray,
    ): DataResult<Unit> {
        val backup = when (val result = createBackup(password)) {
            is DataResult.Failure -> return result
            is DataResult.Success -> result.value
        }
        return withContext(Dispatchers.IO) {
            runDataCatching {
                val stream = resolver.openOutputStream(destination, "wt")
                    ?: throw IOException("The selected destination cannot be opened for writing")
                stream.use { it.write(backup) }
            }
        }
    }

    private suspend fun encode(password: CharArray): ByteArray {
        val payload = BackupPayload(
            readingProgress = database.readingProgressDao().getAll(),
            bookmarks = database.bookmarkDao().getAll(),
            favorites = database.favoriteDao().getAll(),
            notes = database.userNoteDao().getAll(),
            activities = database.activityCompletionDao().getAll(),
            themeMode = settingsRepository.settings.first().themeMode,
        )
        val plaintext = BackupJson.encode(payload).toByteArray(Charsets.UTF_8)

        val salt = BackupCrypto.randomBytes(BackupFormat.KDF_SALT_BYTES)
        val nonce = BackupCrypto.randomBytes(BackupFormat.GCM_NONCE_BYTES)
        val header = BackupHeader(
            formatId = BackupFormat.FORMAT_ID,
            formatVersion = BackupFormat.FORMAT_VERSION,
            exportedAtEpochMillis = clock(),
            appVersionName = appVersionName,
            appVersionCode = appVersionCode,
            kdfAlgorithm = BackupFormat.KDF_ALGORITHM,
            kdfIterations = BackupFormat.KDF_ITERATIONS,
            salt = salt,
            cipherAlgorithm = BackupFormat.CIPHER_ALGORITHM,
            nonce = nonce,
        )

        val prefix = BackupEnvelope.prefix(header)
        val ciphertext = BackupCrypto.encrypt(
            plaintext = plaintext,
            password = password,
            salt = salt,
            nonce = nonce,
            iterations = header.kdfIterations,
            associatedData = prefix,
        )
        return BackupEnvelope.assemble(prefix, ciphertext)
    }
}
