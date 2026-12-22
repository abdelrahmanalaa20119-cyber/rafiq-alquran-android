package com.example.rafiqalquran.data.backup

import java.io.File

/** A copy of all user data taken immediately before a restore replaces it. */
data class RestoreSnapshot(
    val payload: BackupPayload,
    val capturedAtEpochMillis: Long,
)

/**
 * Durable record of an in-flight restore.
 *
 * Room and DataStore cannot share one transaction, so the pre-restore snapshot is written to disk
 * before anything is replaced. If the process dies mid-restore, [BackupRestorer.recoverIfNeeded]
 * finds the journal and puts the previous data back instead of leaving a half-restored state.
 */
class RestoreJournal(directory: File) {

    private val journalFile = File(directory, FILE_NAME)

    fun save(snapshot: RestoreSnapshot) {
        val json = BackupJson.encodeSnapshot(snapshot)
        val temporary = File(journalFile.parentFile, "$FILE_NAME.tmp")
        temporary.writeText(json)
        if (!temporary.renameTo(journalFile)) {
            temporary.copyTo(journalFile, overwrite = true)
            temporary.delete()
        }
    }

    fun read(nowEpochMillis: Long = System.currentTimeMillis()): RestoreSnapshot? {
        if (!journalFile.isFile) return null
        val text = journalFile.readText()
        if (text.isBlank()) return null
        return BackupJson.decodeSnapshot(text, nowEpochMillis)
    }

    fun exists(): Boolean = journalFile.isFile

    fun clear() {
        if (journalFile.exists()) {
            journalFile.delete()
        }
    }

    companion object {
        const val FILE_NAME = "restore_journal.json"
    }
}
