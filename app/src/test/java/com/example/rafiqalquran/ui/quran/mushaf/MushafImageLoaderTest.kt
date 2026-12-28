package com.example.rafiqalquran.ui.quran.mushaf

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Downsampling stays conservative and a bad page is an error state, not a crash. */
@RunWith(RobolectricTestRunner::class)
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
        val result = MushafImageLoader.load(context.assets, page = 605, targetWidthPx = 400)

        assertEquals(MushafPageLoad.Failed, result)
    }
}
