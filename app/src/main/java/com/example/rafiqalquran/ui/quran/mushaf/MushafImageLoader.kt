package com.example.rafiqalquran.ui.quran.mushaf

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.rafiqalquran.data.quran.MushafPageAssets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Decodes bundled Mushaf pages off the main thread and keeps only a small, byte-bounded set of
 * decoded pages in memory.
 *
 * The 604 pages are never all decoded: only what is on screen (plus Compose's own retained pages) is
 * requested, each at a sample size close to the display width, and the least-recently-used pages are
 * evicted once the budget is reached. Nothing here reads from the network or from user storage; the
 * bytes come straight from the APK's assets.
 */
internal object MushafImageLoader {

    private val budgetBytes: Int = run {
        val maxHeap = Runtime.getRuntime().maxMemory()
        // Keep the page cache to a small slice of the heap; the rest is left to the UI and corpus.
        minOf(maxHeap / 6, 64L * 1024 * 1024).toInt()
    }

    private val cache = object : LruCache<String, ImageBitmap>(budgetBytes) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            value.asAndroidBitmap().allocationByteCount
    }

    /**
     * Returns page [page] decoded for a display about [targetWidthPx] wide, or null when the asset
     * cannot be read or decoded (the caller shows an inline error rather than crashing).
     */
    suspend fun load(assets: AssetManager, page: Int, targetWidthPx: Int): ImageBitmap? =
        withContext(Dispatchers.IO) {
            val path = MushafPageAssets.assetPath(page)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            val sample = sampleSize(bounds.outWidth, targetWidthPx)
            val key = "$page@$sample"
            cache.get(key)?.let { return@withContext it }

            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
            }
            val bitmap = assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }
                ?: return@withContext null
            bitmap.asImageBitmap().also { cache.put(key, it) }
        }

    /** Largest power-of-two downsample whose width still covers [targetWidthPx]. */
    internal fun sampleSize(width: Int, targetWidthPx: Int): Int {
        if (targetWidthPx <= 0 || width <= targetWidthPx) return 1
        var sample = 1
        while (width / (sample * 2) >= targetWidthPx) sample *= 2
        return sample
    }

    /** Drops every decoded page, e.g. when the whole reader leaves the composition. */
    fun clear() = cache.evictAll()
}
