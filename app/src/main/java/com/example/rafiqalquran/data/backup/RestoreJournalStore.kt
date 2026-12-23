package com.example.rafiqalquran.data.backup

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
 *
 * Implementations must be atomic: an interrupted write may never destroy the previous snapshot, and
 * a snapshot may only be removed once the restore it protects has fully completed.
 */
interface RestoreJournalStore {

    fun exists(): Boolean

    /** Writes the snapshot atomically. Throws when the write could not be completed. */
    fun save(snapshot: RestoreSnapshot)

    /**
     * Reads the snapshot, or `null` when no journal exists.
     *
     * @throws JournalContentException when a journal exists but cannot be read or decrypted. The
     *   journal is never treated as absent in that case.
     */
    fun read(nowEpochMillis: Long = System.currentTimeMillis()): RestoreSnapshot?

    /** Removes the journal. Called only after the restore has fully completed or been rolled back. */
    fun clear()
}
