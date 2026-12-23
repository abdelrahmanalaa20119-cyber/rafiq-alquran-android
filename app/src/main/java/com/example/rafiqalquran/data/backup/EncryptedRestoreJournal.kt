package com.example.rafiqalquran.data.backup

import android.util.AtomicFile
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.SecureRandom

/**
 * Restore journal stored as an encrypted, atomically written file.
 *
 * Layout:
 * ```
 * magic "RFQJ" (4) | format version (1) | nonce length (1) | nonce (12) | AES-GCM ciphertext
 * ```
 * The header is authenticated as additional data, so editing the format metadata invalidates the
 * file. Writes go through [AtomicFile], which keeps the previous file until the new one is fully
 * written and synced: a crash or a failed write leaves the last valid snapshot in place instead of
 * a half-written journal.
 *
 * The journal holds user notes and other personal data, so it is never stored as plaintext JSON.
 */
class EncryptedRestoreJournal(
    directory: File,
    private val cipher: JournalCipher,
    private val secureRandom: SecureRandom = SecureRandom(),
    /**
     * Test seam for the write lifecycle. Production always uses the platform [AtomicFile]; the
     * override only lets a test fail a write after it has already started.
     */
    openJournalFile: (File) -> AtomicFile = { AtomicFile(it) },
) : RestoreJournalStore {

    private val baseFile = File(directory, FILE_NAME)
    private val atomicFile = openJournalFile(baseFile)

    override fun exists(): Boolean = baseFile.exists() || backupFile().exists()

    override fun save(snapshot: RestoreSnapshot) {
        val plaintext = BackupJson.encodeSnapshot(snapshot).toByteArray(Charsets.UTF_8)
        val nonce = ByteArray(cipher.nonceSize).also(secureRandom::nextBytes)
        val header = buildHeader(nonce)
        val ciphertext = cipher.encrypt(plaintext, nonce, header)

        var stream: FileOutputStream? = null
        try {
            stream = atomicFile.startWrite()
            stream.write(header)
            stream.write(ciphertext)
            atomicFile.finishWrite(stream)
        } catch (error: Exception) {
            stream?.let { atomicFile.failWrite(it) }
            throw error
        }
    }

    override fun read(nowEpochMillis: Long): RestoreSnapshot? {
        if (!exists()) return null
        val bytes = try {
            atomicFile.readFully()
        } catch (error: IOException) {
            throw JournalContentException("Restore journal could not be read", error)
        }
        if (bytes.isEmpty()) {
            throw JournalContentException("Restore journal is empty")
        }

        val headerLength = HEADER_PREFIX_BYTES + cipher.nonceSize
        if (bytes.size <= headerLength) {
            throw JournalContentException("Restore journal is truncated")
        }
        if (!bytes.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
            throw JournalContentException("Restore journal has an unknown format")
        }
        val version = bytes[MAGIC.size].toInt() and 0xFF
        if (version != FORMAT_VERSION) {
            throw JournalContentException("Restore journal format version $version is not supported")
        }
        val nonceLength = bytes[MAGIC.size + 1].toInt() and 0xFF
        if (nonceLength != cipher.nonceSize) {
            throw JournalContentException("Restore journal nonce has an invalid length")
        }

        val header = bytes.copyOfRange(0, headerLength)
        val nonce = bytes.copyOfRange(HEADER_PREFIX_BYTES, headerLength)
        val ciphertext = bytes.copyOfRange(headerLength, bytes.size)
        val plaintext = cipher.decrypt(ciphertext, nonce, header)

        return try {
            BackupJson.decodeSnapshot(String(plaintext, Charsets.UTF_8), nowEpochMillis)
        } catch (error: BackupException) {
            throw JournalContentException("Restore journal content is invalid", error)
        }
    }

    override fun clear() {
        atomicFile.delete()
        val backup = backupFile()
        if (backup.exists() && !backup.delete()) {
            // A surviving backup file would resurrect the snapshot on the next start, so a failed
            // removal must surface instead of being reported as a successful cleanup.
            throw IOException("Restore journal could not be removed")
        }
    }

    private fun buildHeader(nonce: ByteArray): ByteArray {
        val header = ByteArray(HEADER_PREFIX_BYTES + nonce.size)
        MAGIC.copyInto(header, 0)
        header[MAGIC.size] = FORMAT_VERSION.toByte()
        header[MAGIC.size + 1] = nonce.size.toByte()
        nonce.copyInto(header, HEADER_PREFIX_BYTES)
        return header
    }

    private fun backupFile(): File = File("${baseFile.path}.bak")

    companion object {
        const val FILE_NAME = "restore_journal.bin"
        const val FORMAT_VERSION = 1

        val MAGIC = byteArrayOf(0x52, 0x46, 0x51, 0x4A) // "RFQJ"

        private const val HEADER_PREFIX_BYTES = 6 // magic + version + nonce length
    }
}
