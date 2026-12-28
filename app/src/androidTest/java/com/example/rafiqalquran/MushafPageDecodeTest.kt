package com.example.rafiqalquran

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.rafiqalquran.data.quran.KfgqpcEdition
import com.example.rafiqalquran.data.quran.MushafPageAssets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Decodes every bundled page on a real Android runtime.
 *
 * The JVM pack test proves the bytes and manifest agree; this proves the platform decoder actually
 * reads all 604 lossless WebP pages from the APK assets with no network and no external storage. It
 * runs only when a device or emulator is connected.
 */
@RunWith(AndroidJUnit4::class)
class MushafPageDecodeTest {

    private val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets

    @Test
    fun everyBundledPageDecodesToTheExpectedSize() {
        var decoded = 0
        for (page in 1..KfgqpcEdition.PAGE_COUNT) {
            val path = MushafPageAssets.assetPath(page)
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = false }
            val bitmap = assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }
            assertNotNull("page $page failed to decode from $path", bitmap)
            try {
                assertEquals("page $page width", 1595, bitmap!!.width)
                assertEquals("page $page height", 2280, bitmap.height)
            } finally {
                bitmap?.recycle()
            }
            decoded++
        }
        assertEquals(KfgqpcEdition.PAGE_COUNT, decoded)
    }
}
