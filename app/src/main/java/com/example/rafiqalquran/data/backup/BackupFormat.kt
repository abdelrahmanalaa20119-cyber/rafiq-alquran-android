package com.example.rafiqalquran.data.backup

import java.util.Base64
import org.json.JSONException
import org.json.JSONObject

/**
 * Manual backup file format.
 *
 * Layout of a backup file:
 * ```
 * magic "RFQB" (4 bytes) | envelope version (1 byte) | header length (4 bytes, big endian)
 * | header JSON (UTF-8) | AES-GCM ciphertext (payload JSON + 16 byte tag)
 * ```
 * Everything up to and including the header is passed to AES-GCM as additional authenticated
 * data, so tampering with the metadata invalidates the whole file.
 */
object BackupFormat {

    const val FORMAT_ID = "rafiq-alquran-backup"
    const val FORMAT_VERSION = 1
    const val ENVELOPE_VERSION = 1
    const val FILE_EXTENSION = "rfqbak"
    const val MIME_TYPE = "application/octet-stream"

    val MAGIC = byteArrayOf(0x52, 0x46, 0x51, 0x42) // "RFQB"
    const val ENVELOPE_PREFIX_BYTES = 9 // magic + version + header length
    const val MAX_HEADER_BYTES = 16 * 1024
    const val MAX_BACKUP_BYTES = 64 * 1024 * 1024

    /**
     * PBKDF2-HMAC-SHA256 work factor for new backups.
     *
     * 600 000 iterations follows the current OWASP guidance for PBKDF2-HMAC-SHA256 with a 256-bit
     * key, and costs roughly a third of a second on the hardware this project can measure. Older
     * backups stay readable because the iteration count travels in the authenticated header; see
     * [KDF_LEGACY_ITERATIONS].
     */
    const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    const val KDF_ITERATIONS = 600_000

    /** Work factor written by Phase 3 backups. Accepted on restore for compatibility. */
    const val KDF_LEGACY_ITERATIONS = 210_000

    /** Lower bound accepted on restore; anything below is rejected before any key derivation. */
    const val KDF_MIN_ITERATIONS = 100_000

    /**
     * Upper bound accepted on restore. A file that asks for more work than this is rejected before
     * deriving a key, so a crafted backup cannot pin a core for minutes.
     */
    const val KDF_MAX_ITERATIONS = 1_000_000
    const val KDF_SALT_BYTES = 16
    const val KEY_BITS = 256

    const val CIPHER_ALGORITHM = "AES/GCM/NoPadding"
    const val GCM_TAG_BITS = 128
    const val GCM_NONCE_BYTES = 12

    /**
     * Minimum passphrase length enforced when creating a backup.
     *
     * Eight characters is a floor, not a recommendation: the file is offline-attackable, so the UI
     * should steer users towards a long passphrase or a generated one.
     */
    const val MIN_PASSWORD_LENGTH = 8

    /** Tolerated clock skew when validating record timestamps against "now". */
    const val MAX_FUTURE_SKEW_MILLIS = 24L * 60L * 60L * 1000L
}

/** Reasons a backup file cannot be read. */
sealed class BackupException(message: String, cause: Throwable? = null) : Exception(message, cause) {

    /** Wrong magic, truncated file, unreadable header or payload. */
    class Malformed(reason: String, cause: Throwable? = null) : BackupException(reason, cause)

    /** The file is a Rafiq Al-Quran backup, but of a format this build does not support. */
    class UnsupportedVersion(reason: String) : BackupException(reason)

    /** AES-GCM authentication failed: wrong passphrase or corrupted content. */
    class Authentication : BackupException(
        "Backup could not be authenticated: wrong passphrase or corrupted file",
    )

    /** Authenticated, decrypted, but structurally or semantically invalid. */
    class InvalidContent(reason: String) : BackupException(reason)
}

/** Authenticated metadata of a backup file. */
data class BackupHeader(
    val formatId: String,
    val formatVersion: Int,
    val exportedAtEpochMillis: Long,
    val appVersionName: String,
    val appVersionCode: Long,
    val kdfAlgorithm: String,
    val kdfIterations: Int,
    val salt: ByteArray,
    val cipherAlgorithm: String,
    val nonce: ByteArray,
) {

    fun toJson(): JSONObject = JSONObject().apply {
        put(KEY_FORMAT_ID, formatId)
        put(KEY_FORMAT_VERSION, formatVersion)
        put(KEY_EXPORTED_AT, exportedAtEpochMillis)
        put(KEY_APP_VERSION_NAME, appVersionName)
        put(KEY_APP_VERSION_CODE, appVersionCode)
        put(
            KEY_KDF,
            JSONObject().apply {
                put(KEY_KDF_ALGORITHM, kdfAlgorithm)
                put(KEY_KDF_ITERATIONS, kdfIterations)
                put(KEY_KDF_SALT, Base64.getEncoder().encodeToString(salt))
            },
        )
        put(
            KEY_CIPHER,
            JSONObject().apply {
                put(KEY_CIPHER_ALGORITHM, cipherAlgorithm)
                put(KEY_CIPHER_NONCE, Base64.getEncoder().encodeToString(nonce))
            },
        )
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BackupHeader) return false
        return formatId == other.formatId &&
            formatVersion == other.formatVersion &&
            exportedAtEpochMillis == other.exportedAtEpochMillis &&
            appVersionName == other.appVersionName &&
            appVersionCode == other.appVersionCode &&
            kdfAlgorithm == other.kdfAlgorithm &&
            kdfIterations == other.kdfIterations &&
            salt.contentEquals(other.salt) &&
            cipherAlgorithm == other.cipherAlgorithm &&
            nonce.contentEquals(other.nonce)
    }

    override fun hashCode(): Int {
        var result = formatId.hashCode()
        result = 31 * result + formatVersion
        result = 31 * result + exportedAtEpochMillis.hashCode()
        result = 31 * result + appVersionName.hashCode()
        result = 31 * result + appVersionCode.hashCode()
        result = 31 * result + kdfAlgorithm.hashCode()
        result = 31 * result + kdfIterations
        result = 31 * result + salt.contentHashCode()
        result = 31 * result + cipherAlgorithm.hashCode()
        result = 31 * result + nonce.contentHashCode()
        return result
    }

    companion object {
        private const val KEY_FORMAT_ID = "formatId"
        private const val KEY_FORMAT_VERSION = "formatVersion"
        private const val KEY_EXPORTED_AT = "exportedAtEpochMillis"
        private const val KEY_APP_VERSION_NAME = "appVersionName"
        private const val KEY_APP_VERSION_CODE = "appVersionCode"
        private const val KEY_KDF = "kdf"
        private const val KEY_KDF_ALGORITHM = "algorithm"
        private const val KEY_KDF_ITERATIONS = "iterations"
        private const val KEY_KDF_SALT = "salt"
        private const val KEY_CIPHER = "cipher"
        private const val KEY_CIPHER_ALGORITHM = "algorithm"
        private const val KEY_CIPHER_NONCE = "nonce"

        fun fromJson(json: JSONObject): BackupHeader = try {
            val kdf = json.getJSONObject(KEY_KDF)
            val cipher = json.getJSONObject(KEY_CIPHER)
            BackupHeader(
                formatId = json.getString(KEY_FORMAT_ID),
                formatVersion = json.getInt(KEY_FORMAT_VERSION),
                exportedAtEpochMillis = json.getLong(KEY_EXPORTED_AT),
                appVersionName = json.getString(KEY_APP_VERSION_NAME),
                appVersionCode = json.getLong(KEY_APP_VERSION_CODE),
                kdfAlgorithm = kdf.getString(KEY_KDF_ALGORITHM),
                kdfIterations = kdf.getInt(KEY_KDF_ITERATIONS),
                salt = Base64.getDecoder().decode(kdf.getString(KEY_KDF_SALT)),
                cipherAlgorithm = cipher.getString(KEY_CIPHER_ALGORITHM),
                nonce = Base64.getDecoder().decode(cipher.getString(KEY_CIPHER_NONCE)),
            )
        } catch (error: JSONException) {
            throw BackupException.Malformed("Backup header is malformed", error)
        } catch (error: IllegalArgumentException) {
            throw BackupException.Malformed("Backup header contains invalid encoding", error)
        }
    }
}
