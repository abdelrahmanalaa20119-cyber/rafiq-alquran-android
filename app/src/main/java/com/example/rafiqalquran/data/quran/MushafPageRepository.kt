package com.example.rafiqalquran.data.quran

import android.content.Context
import java.io.InputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Loads the bundled Mushaf descriptors once and hands out immutable views: the verified KFGQPC page
 * index (page ↔ ayah) and the generated page-pack manifest (page ↔ image).
 *
 * Both files are packaged assets, so this never performs I/O over the network or the user's storage;
 * a device that has the app installed can always open a page offline.
 */
class MushafPageRepository(
    private val openIndex: () -> InputStream,
    private val openManifest: () -> InputStream,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    private val lock = Mutex()

    @Volatile
    private var cachedIndex: KfgqpcPageIndex? = null

    @Volatile
    private var cachedManifest: MushafManifest? = null

    suspend fun pageIndex(): KfgqpcPageIndex = cachedIndex ?: lock.withLock {
        cachedIndex ?: withContext(ioDispatcher) {
            openIndex().use { KfgqpcPageIndexParser.parse(it) }
        }.also { cachedIndex = it }
    }

    suspend fun manifest(): MushafManifest = cachedManifest ?: lock.withLock {
        cachedManifest ?: withContext(ioDispatcher) {
            MushafManifestParser.parse(openManifest())
        }.also { cachedManifest = it }
    }

    companion object {

        fun from(context: Context): MushafPageRepository {
            val assets = context.applicationContext.assets
            return MushafPageRepository(
                openIndex = { assets.open(KfgqpcEdition.PAGE_INDEX_ASSET_PATH) },
                openManifest = { assets.open(MushafPageAssets.MANIFEST_ASSET_PATH) },
            )
        }
    }
}
