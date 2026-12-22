package com.example.rafiqalquran.data.backup

import android.content.Context
import java.io.File

/**
 * Builds the production restore journal.
 *
 * The journal lives in `noBackupFilesDir`, which Android never includes in automatic backup or
 * device transfer, and its contents are encrypted with a Keystore-held key.
 */
object RestoreJournalFactory {

    const val DIRECTORY_NAME = "restore"

    fun create(context: Context): RestoreJournalStore = EncryptedRestoreJournal(
        directory = File(context.noBackupFilesDir, DIRECTORY_NAME).apply { mkdirs() },
        cipher = AesGcmJournalCipher(KeystoreJournalKeyProvider()),
    )
}
