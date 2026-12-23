package com.example.rafiqalquran.data.backup

import java.nio.ByteBuffer
import org.json.JSONException
import org.json.JSONObject

/** A parsed backup file: authenticated prefix (AAD), header and ciphertext. */
internal class ParsedBackup(
    val header: BackupHeader,
    val authenticatedPrefix: ByteArray,
    val ciphertext: ByteArray,
)

internal object BackupEnvelope {

    /** Builds the authenticated prefix (magic, envelope version, header length, header JSON). */
    fun prefix(header: BackupHeader): ByteArray {
        val headerBytes = header.toJson().toString().toByteArray(Charsets.UTF_8)
        if (headerBytes.size > BackupFormat.MAX_HEADER_BYTES) {
            throw BackupException.Malformed("Backup header exceeds the maximum size")
        }
        val buffer = ByteBuffer.allocate(BackupFormat.ENVELOPE_PREFIX_BYTES + headerBytes.size)
        buffer.put(BackupFormat.MAGIC)
        buffer.put(BackupFormat.ENVELOPE_VERSION.toByte())
        buffer.putInt(headerBytes.size)
        buffer.put(headerBytes)
        return buffer.array()
    }

    fun assemble(prefix: ByteArray, ciphertext: ByteArray): ByteArray = prefix + ciphertext

    fun parse(bytes: ByteArray): ParsedBackup {
        if (bytes.size > BackupFormat.MAX_BACKUP_BYTES) {
            throw BackupException.Malformed("Backup file exceeds the maximum size")
        }
        if (bytes.size < BackupFormat.ENVELOPE_PREFIX_BYTES + BackupFormat.GCM_TAG_BITS / 8) {
            throw BackupException.Malformed("Backup file is truncated")
        }
        if (!bytes.copyOfRange(0, BackupFormat.MAGIC.size).contentEquals(BackupFormat.MAGIC)) {
            throw BackupException.Malformed("File is not a Rafiq Al-Quran backup")
        }
        val envelopeVersion = bytes[BackupFormat.MAGIC.size].toInt() and 0xFF
        if (envelopeVersion != BackupFormat.ENVELOPE_VERSION) {
            throw BackupException.UnsupportedVersion(
                "Unsupported backup container version $envelopeVersion",
            )
        }
        val headerLength = ByteBuffer.wrap(
            bytes,
            BackupFormat.MAGIC.size + 1,
            Int.SIZE_BYTES,
        ).int
        if (headerLength <= 0 || headerLength > BackupFormat.MAX_HEADER_BYTES) {
            throw BackupException.Malformed("Backup header length is invalid")
        }
        val prefixEnd = BackupFormat.ENVELOPE_PREFIX_BYTES + headerLength
        if (prefixEnd >= bytes.size) {
            throw BackupException.Malformed("Backup file is truncated")
        }
        val header = try {
            BackupHeader.fromJson(JSONObject(String(bytes, BackupFormat.ENVELOPE_PREFIX_BYTES, headerLength, Charsets.UTF_8)))
        } catch (error: JSONException) {
            throw BackupException.Malformed("Backup header is malformed", error)
        }
        return ParsedBackup(
            header = header,
            authenticatedPrefix = bytes.copyOfRange(0, prefixEnd),
            ciphertext = bytes.copyOfRange(prefixEnd, bytes.size),
        )
    }
}
