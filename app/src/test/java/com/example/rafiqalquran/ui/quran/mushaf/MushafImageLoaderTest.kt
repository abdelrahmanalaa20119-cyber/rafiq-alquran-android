package com.example.rafiqalquran.ui.quran.mushaf

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** Downsampling stays conservative and a bad page is an error state, not a crash. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MushafImageLoaderTest {

    @Test
    fun sampleSizeIsTheLargestPowerOfTwoThatStillCoversTheTarget() {
        assertEquals(1, MushafImageLoader.sampleSize(width = 1595, targetWidthPx = 1595))
        assertEquals(1, MushafImageLoader.sampleSize(width = 1595, targetWidthPx = 1000))
        assertEquals(2, MushafImageLoader.sampleSize(width = 1595, targetWidthPx = 400))
        assertEquals(4, MushafImageLoader.sampleSize(width = 1595, targetWidthPx = 200))
        assertEquals(1, MushafImageLoader.sampleSize(width = 300, targetWidthPx = 0))
        assertEquals(1, MushafImageLoader.sampleSize(width = 300, targetWidthPx = 800))
    }

    @Test
    fun aPageOutsideThePackIsReportedAsFailedInsteadOfThrowing() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        MushafImageLoader.clear()

        val result = MushafImageLoader.load(context.assets, page = 605, targetWidthPx = 400)

        assertEquals(MushafPageLoad.Failed, result)
        assertEquals("a rejected page must not occupy the cache", 0, MushafImageLoader.cachedEntryCount())
    }

    @Test
    fun aRealPageDecodesOffTheMainThreadAndIsReusedFromTheCache() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        MushafImageLoader.clear()

        val first = MushafImageLoader.load(context.assets, page = 1, targetWidthPx = 400)
        assertTrue("page 1 must decode from the bundled asset", first is MushafPageLoad.Ready)
        val bitmap = (first as MushafPageLoad.Ready).bitmap
        assertTrue("decoded width", bitmap.width > 0)
        assertTrue("decoded ${bitmap.width}x${bitmap.height}", bitmap.height > bitmap.width)
        assertEquals(1, MushafImageLoader.cachedEntryCount())

        val second = MushafImageLoader.load(context.assets, page = 1, targetWidthPx = 400)
        assertSame("a cache hit returns the same decoded page", bitmap, (second as MushafPageLoad.Ready).bitmap)

        MushafImageLoader.clear()
        assertEquals("leaving the reader releases decoded pages", 0, MushafImageLoader.cachedEntryCount())
    }

    @Test
    fun theCacheBudgetStaysASmallSliceOfTheHeap() {
        assertTrue(MushafImageLoader.cacheBudgetBytes > 0)
        assertTrue(MushafImageLoader.cacheBudgetBytes <= 64 * 1024 * 1024)
    }
}
