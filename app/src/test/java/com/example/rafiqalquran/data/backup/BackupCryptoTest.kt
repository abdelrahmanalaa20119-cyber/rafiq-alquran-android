package com.example.rafiqalquran.data.backup

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCryptoTest {

    private val password = "correct horse battery".toCharArray()
    private val iterations = BackupFormat.KDF_MIN_ITERATIONS
    private val plaintext = "{\"bookmarks\":[]}".toByteArray(Charsets.UTF_8)
    private val associatedData = "RFQB-header".toByteArray(Charsets.UTF_8)

    @Test
    fun roundTripRecoversPlaintext() {
        val salt = BackupCrypto.randomBytes(BackupFormat.KDF_SALT_BYTES)
        val nonce = BackupCrypto.randomBytes(BackupFormat.GCM_NONCE_BYTES)

        val ciphertext = BackupCrypto.encrypt(plaintext, password, salt, nonce, iterations, associatedData)
        val decrypted = BackupCrypto.decrypt(ciphertext, password, salt, nonce, iterations, associatedData)

        assertArrayEquals(plaintext, decrypted)
        assertFalse(ciphertext.contentEquals(plaintext))
    }

    @Test
    fun wrongPassphraseFailsAuthentication() {
        val salt = BackupCrypto.randomBytes(BackupFormat.KDF_SALT_BYTES)
        val nonce = BackupCrypto.randomBytes(BackupFormat.GCM_NONCE_BYTES)
        val ciphertext = BackupCrypto.encrypt(plaintext, password, salt, nonce, iterations, associatedData)

        assertThrows(BackupException.Authentication::class.java) {
            BackupCrypto.decrypt(ciphertext, "wrong passphrase".toCharArray(), salt, nonce, iterations, associatedData)
        }
    }

    @Test
    fun modifiedAssociatedDataFailsAuthentication() {
        val salt = BackupCrypto.randomBytes(BackupFormat.KDF_SALT_BYTES)
        val nonce = BackupCrypto.randomBytes(BackupFormat.GCM_NONCE_BYTES)
        val ciphertext = BackupCrypto.encrypt(plaintext, password, salt, nonce, iterations, associatedData)

        assertThrows(BackupException.Authentication::class.java) {
            BackupCrypto.decrypt(ciphertext, password, salt, nonce, iterations, "tampered".toByteArray())
        }
    }

    @Test
    fun modifiedCiphertextFailsAuthentication() {
        val salt = BackupCrypto.randomBytes(BackupFormat.KDF_SALT_BYTES)
        val nonce = BackupCrypto.randomBytes(BackupFormat.GCM_NONCE_BYTES)
        val ciphertext = BackupCrypto.encrypt(plaintext, password, salt, nonce, iterations, associatedData)
        val tampered = ciphertext.copyOf().also { it[0] = (it[0] + 1).toByte() }

        assertThrows(BackupException.Authentication::class.java) {
            BackupCrypto.decrypt(tampered, password, salt, nonce, iterations, associatedData)
        }
    }

    @Test
    fun everyBackupUsesFreshSaltAndNonce() {
        val firstSalt = BackupCrypto.randomBytes(BackupFormat.KDF_SALT_BYTES)
        val secondSalt = BackupCrypto.randomBytes(BackupFormat.KDF_SALT_BYTES)
        val firstNonce = BackupCrypto.randomBytes(BackupFormat.GCM_NONCE_BYTES)
        val secondNonce = BackupCrypto.randomBytes(BackupFormat.GCM_NONCE_BYTES)

        assertFalse(firstSalt.contentEquals(secondSalt))
        assertFalse(firstNonce.contentEquals(secondNonce))
        assertTrue(firstSalt.size == BackupFormat.KDF_SALT_BYTES)
        assertTrue(firstNonce.size == BackupFormat.GCM_NONCE_BYTES)
    }

    @Test
    fun aDifferentNonceProducesDifferentCiphertext() {
        val salt = BackupCrypto.randomBytes(BackupFormat.KDF_SALT_BYTES)
        val firstNonce = BackupCrypto.randomBytes(BackupFormat.GCM_NONCE_BYTES)
        val secondNonce = BackupCrypto.randomBytes(BackupFormat.GCM_NONCE_BYTES)

        val first = BackupCrypto.encrypt(plaintext, password, salt, firstNonce, iterations, associatedData)
        val second = BackupCrypto.encrypt(plaintext, password, salt, secondNonce, iterations, associatedData)

        assertFalse(first.contentEquals(second))
        assertArrayEquals(
            plaintext,
            BackupCrypto.decrypt(first, password, salt, firstNonce, iterations, associatedData),
        )
        assertArrayEquals(
            plaintext,
            BackupCrypto.decrypt(second, password, salt, secondNonce, iterations, associatedData),
        )
    }
}
