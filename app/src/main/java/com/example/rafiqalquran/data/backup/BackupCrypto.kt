package com.example.rafiqalquran.data.backup

import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Passphrase-based AES-GCM authenticated encryption.
 *
 * Only platform primitives are used: `PBKDF2WithHmacSHA256` for key derivation and
 * `AES/GCM/NoPadding` with a 128-bit tag for encryption. The salt and nonce are generated with
 * [SecureRandom] for every backup.
 */
internal object BackupCrypto {

    private val secureRandom = SecureRandom()

    fun randomBytes(size: Int): ByteArray = ByteArray(size).also { secureRandom.nextBytes(it) }

    fun encrypt(
        plaintext: ByteArray,
        password: CharArray,
        salt: ByteArray,
        nonce: ByteArray,
        iterations: Int,
        associatedData: ByteArray,
    ): ByteArray {
        val cipher = Cipher.getInstance(BackupFormat.CIPHER_ALGORITHM)
        cipher.init(
            Cipher.ENCRYPT_MODE,
            deriveKey(password, salt, iterations),
            GCMParameterSpec(BackupFormat.GCM_TAG_BITS, nonce),
        )
        cipher.updateAAD(associatedData)
        return cipher.doFinal(plaintext)
    }

    fun decrypt(
        ciphertext: ByteArray,
        password: CharArray,
        salt: ByteArray,
        nonce: ByteArray,
        iterations: Int,
        associatedData: ByteArray,
    ): ByteArray {
        val cipher = Cipher.getInstance(BackupFormat.CIPHER_ALGORITHM)
        try {
            cipher.init(
                Cipher.DECRYPT_MODE,
                deriveKey(password, salt, iterations),
                GCMParameterSpec(BackupFormat.GCM_TAG_BITS, nonce),
            )
            cipher.updateAAD(associatedData)
            return cipher.doFinal(ciphertext)
        } catch (_: GeneralSecurityException) {
            // AEADBadTagException is the expected case; a wrong passphrase and a corrupted file
            // are deliberately indistinguishable to the caller.
            throw BackupException.Authentication()
        }
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val specification = PBEKeySpec(password, salt, iterations, BackupFormat.KEY_BITS)
        try {
            val factory = SecretKeyFactory.getInstance(BackupFormat.KDF_ALGORITHM)
            return SecretKeySpec(factory.generateSecret(specification).encoded, "AES")
        } finally {
            specification.clearPassword()
        }
    }
}
