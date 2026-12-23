package com.example.rafiqalquran.data.quran

import android.content.Context
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Loads the canonical Quran once and hands out an immutable, read-only view of it.
 *
 * The repository has no write path of any kind: the canonical text and its structure cannot be
 * modified through this API, and user data (bookmarks, notes, progress) never lives here.
 */
class QuranContentRepository(
    private val source: QuranAssetSource,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    private val lock = Mutex()

    @Volatile
    private var cached: QuranContent? = null

    suspend fun content(): QuranContent = cached ?: lock.withLock {
        cached ?: load().also { cached = it }
    }

    private suspend fun load(): QuranContent = withContext(ioDispatcher) {
        source.openTextXml().use { text ->
            source.openMetadataXml().use { metadata ->
                QuranContentLoader.load(text, metadata)
            }
        }
    }

    companion object {
        fun from(context: Context): QuranContentRepository =
            QuranContentRepository(AssetQuranAssetSource(context.applicationContext))
    }
}
