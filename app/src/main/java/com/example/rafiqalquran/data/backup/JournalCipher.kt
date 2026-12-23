package com.example.rafiqalquran.data.backup

import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The journal encryption key is missing, invalidated or unusable. */
class JournalKeyException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Journal bytes exist but cannot be read, decrypted or authenticated. */
class JournalContentException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Supplies the AES key used for the internal restore journal. */
interface JournalKeyProvider {

    /** Returns the existing key or creates one. Throws [JournalKeyException] when unavailable. */
    fun getOrCreateKey(): SecretKey
}

/**
 * Authenticated encryption for the restore journal.
 *
 * Kept as an interface so the journal format and its failure handling can be tested without the
 * Android Keystore, which has no working provider in a JVM unit test.
 */
interface JournalCipher {

    val nonceSize: Int

    fun encrypt(plaintext: ByteArray, nonce: ByteArray, associatedData: ByteArray): ByteArray

    /** Throws [JournalContentException] when the ciphertext or the metadata is not authentic. */
    fun decrypt(ciphertext: ByteArray, nonce: ByteArray, associatedData: ByteArray): ByteArray
}

/** AES-256-GCM journal encryption with a fresh random nonce per write. */
class AesGcmJournalCipher(
    private val keyProvider: JournalKeyProvider,
) : JournalCipher {

    override val nonceSize: Int = NONCE_BYTES

    override fun encrypt(
        plaintext: ByteArray,
        nonce: ByteArray,
        associatedData: ByteArray,
    ): ByteArray = try {
        val cipher = Cipher.getInstance(ALGORITHM)
        cipher.init(
            Cipher.ENCRYPT_MODE,
            keyProvider.getOrCreateKey(),
            GCMParameterSpec(TAG_BITS, nonce),
        )
        cipher.updateAAD(associatedData)
        cipher.doFinal(plaintext)
    } catch (error: JournalKeyException) {
        throw error
    } catch (error: GeneralSecurityException) {
        throw JournalContentException("Restore journal could not be encrypted", error)
    }

    override fun decrypt(
        ciphertext: ByteArray,
        nonce: ByteArray,
        associatedData: ByteArray,
    ): ByteArray = try {
        val cipher = Cipher.getInstance(ALGORITHM)
        cipher.init(
            Cipher.DECRYPT_MODE,
            keyProvider.getOrCreateKey(),
            GCMParameterSpec(TAG_BITS, nonce),
        )
        cipher.updateAAD(associatedData)
        cipher.doFinal(ciphertext)
    } catch (error: JournalKeyException) {
        throw error
    } catch (error: GeneralSecurityException) {
        throw JournalContentException("Restore journal could not be decrypted", error)
    }

    companion object {
        const val ALGORITHM = "AES/GCM/NoPadding"
        const val NONCE_BYTES = 12
        const val TAG_BITS = 128
    }
}
