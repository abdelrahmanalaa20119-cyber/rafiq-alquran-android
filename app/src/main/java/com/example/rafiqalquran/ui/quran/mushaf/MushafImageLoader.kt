package com.example.rafiqalquran.ui.quran.mushaf

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.rafiqalquran.data.quran.MushafPageAssets
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Outcome of one page decode, so the UI can tell "still loading" from "failed". */
internal sealed interface MushafPageLoad {
    data class Ready(val bitmap: ImageBitmap) : MushafPageLoad

    data object Failed : MushafPageLoad
}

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
     * Returns page [page] decoded for a display about [targetWidthPx] wide.
     *
     * A missing asset, an unreadable stream or a decode failure is reported as
     * [MushafPageLoad.Failed] so the reader can show an error instead of crashing or sitting on the
     * loading state forever.
     */
    suspend fun load(assets: AssetManager, page: Int, targetWidthPx: Int): MushafPageLoad =
        withContext(Dispatchers.IO) {
            // Reject an out-of-range page before touching the assets; MushafPageAssets.assetPath
            // requires a valid page and throwing here would be a programming error, not a load
            // failure. Callers only pass pages from the verified index, so this is a guard.
            if (!MushafPageAssets.isValidPage(page)) return@withContext MushafPageLoad.Failed

            val path = MushafPageAssets.assetPath(page)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val readable = try {
                assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
                bounds.outWidth > 0 && bounds.outHeight > 0
            } catch (io: IOException) {
                false
            }
            if (!readable) return@withContext MushafPageLoad.Failed

            val sample = sampleSize(bounds.outWidth, targetWidthPx)
            val key = "$page@$sample"
            cache.get(key)?.let { return@withContext MushafPageLoad.Ready(it) }

            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
            }
            val bitmap = try {
                assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }
            } catch (io: IOException) {
                null
            } catch (oom: OutOfMemoryError) {
                // A full-size 1595x2280 ARGB decode is ~14.5 MB. On a device that is already close
                // to its heap limit the allocation can fail; dropping the cache and reporting a
                // retryable failure is safer than taking the process down. This catch is confined
                // to the pixel decode, so unrelated fatal VM errors still propagate.
                cache.evictAll()
                null
            } ?: return@withContext MushafPageLoad.Failed
            MushafPageLoad.Ready(bitmap.asImageBitmap()).also { cache.put(key, it.bitmap) }
        }

    /** Decoded pages currently held; exposed for deterministic cache tests and diagnostics. */
    internal fun cachedEntryCount(): Int = cache.snapshot().size

    internal val cacheBudgetBytes: Int get() = budgetBytes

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
