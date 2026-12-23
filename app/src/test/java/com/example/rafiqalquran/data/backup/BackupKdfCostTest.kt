package com.example.rafiqalquran.data.backup

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cost of the reviewed work factor, measured on the machine that runs the build.
 *
 * No low-end Android device is available here, so this is a JVM measurement and is treated as a
 * sanity bound rather than a device benchmark. The chosen work factor is justified in
 * [BackupFormat.KDF_ITERATIONS].
 */
class BackupKdfCostTest {

    @Test
    fun defaultWorkFactorStaysWithinAnInteractiveBudget() {
        val password = "a strong passphrase".toCharArray()
        val salt = BackupCrypto.randomBytes(BackupFormat.KDF_SALT_BYTES)
        val nonce = BackupCrypto.randomBytes(BackupFormat.GCM_NONCE_BYTES)
        val plaintext = ByteArray(32 * 1024)
        val associatedData = "RFQB-benchmark".toByteArray()

        // Warm up so the measured run reflects steady-state cost rather than class loading.
        BackupCrypto.encrypt(
            plaintext, password, salt, nonce, BackupFormat.KDF_MIN_ITERATIONS, associatedData,
        )

        val startedAt = System.nanoTime()
        BackupCrypto.encrypt(
            plaintext, password, salt, nonce, BackupFormat.KDF_ITERATIONS, associatedData,
        )
        val elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000

        println(
            "PBKDF2-HMAC-SHA256 x${BackupFormat.KDF_ITERATIONS} + AES-GCM: ${elapsedMillis}ms " +
                "(JVM measurement, not a device benchmark)",
        )
        assertTrue(
            "key derivation at ${BackupFormat.KDF_ITERATIONS} took ${elapsedMillis}ms",
            elapsedMillis < 5_000,
        )
    }

    @Test
    fun theLegacyWorkFactorStaysInsideTheAcceptedRange() {
        assertTrue(
            BackupFormat.KDF_LEGACY_ITERATIONS in
                BackupFormat.KDF_MIN_ITERATIONS..BackupFormat.KDF_MAX_ITERATIONS,
        )
        assertTrue(BackupFormat.KDF_ITERATIONS > BackupFormat.KDF_LEGACY_ITERATIONS)
    }
}
