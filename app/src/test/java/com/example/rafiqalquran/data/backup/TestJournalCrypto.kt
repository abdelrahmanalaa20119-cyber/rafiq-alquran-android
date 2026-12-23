package com.example.rafiqalquran.data.backup

import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Journal crypto for tests.
 *
 * The Android Keystore has no working provider in a JVM unit test, so tests use the same
 * [AesGcmJournalCipher] with a real AES-256 key generated in memory. Only the key source differs
 * from production; the format, nonce handling and authentication path are the real ones.
 */
internal fun generateTestJournalKey(): SecretKey =
    KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

internal class FixedJournalKeyProvider(private val key: SecretKey) : JournalKeyProvider {
    override fun getOrCreateKey(): SecretKey = key
}

internal fun testJournalCipher(key: SecretKey = generateTestJournalKey()): JournalCipher =
    AesGcmJournalCipher(FixedJournalKeyProvider(key))

/** A cipher whose encryption always fails, to simulate a write that dies before it completes. */
internal class FailingEncryptJournalCipher(private val delegate: JournalCipher) : JournalCipher {
    override val nonceSize: Int get() = delegate.nonceSize

    override fun encrypt(
        plaintext: ByteArray,
        nonce: ByteArray,
        associatedData: ByteArray,
    ): ByteArray = throw IllegalStateException("simulated encryption failure")

    override fun decrypt(
        ciphertext: ByteArray,
        nonce: ByteArray,
        associatedData: ByteArray,
    ): ByteArray = delegate.decrypt(ciphertext, nonce, associatedData)
}
