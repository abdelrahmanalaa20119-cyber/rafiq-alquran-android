package com.example.rafiqalquran.data.quran

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking

/** Shared access to the packaged assets for the Quran tests. */
internal object QuranTestAssets {

    val context: Context get() = ApplicationProvider.getApplicationContext()

    fun bytes(assetPath: String): ByteArray = context.assets.open(assetPath).use { it.readBytes() }

    fun text(assetPath: String): String = bytes(assetPath).toString(Charsets.UTF_8)

    fun sha256(assetPath: String): String = sha256(bytes(assetPath))

    fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** The canonical content, loaded once per test class that touches it. */
    val content: QuranContent by lazy {
        runBlocking { QuranContentRepository.from(context).content() }
    }
}
