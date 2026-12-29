package com.example.rafiqalquran.ui.quran

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroImageCacheTest {

    @Test
    fun byteBoundEvictsTheLeastRecentlyUsedEntry() {
        val cache = cache(maxBytes = 10)

        cache.put("a", ByteArray(6))
        cache.put("b", ByteArray(6))

        assertNull(cache.get("a"))
        assertEquals(6, cache.get("b")!!.size)
        assertEquals(6, cache.sizeBytes())
        assertEquals(1, cache.entryCount())
    }

    @Test
    fun replacingTheSameKeyAccountsForTheNewAllocation() {
        val cache = cache(maxBytes = 10)

        cache.put("a", ByteArray(6))
        cache.put("a", ByteArray(4))

        assertEquals(4, cache.get("a")!!.size)
        assertEquals(4, cache.sizeBytes())
    }

    @Test
    fun anAllocationLargerThanTheBudgetIsNotRetained() {
        val cache = cache(maxBytes = 5)

        cache.put("too-large", ByteArray(6))

        assertNull(cache.get("too-large"))
        assertEquals(0, cache.sizeBytes())
    }

    @Test
    fun exclusivePutDropsOlderWidthOrOrientationVariants() {
        val cache = cache(maxBytes = 100)

        cache.putExclusive("portrait", ByteArray(6))
        cache.putExclusive("landscape", ByteArray(6))

        assertNull(cache.get("portrait"))
        assertEquals(6, cache.get("landscape")!!.size)
        assertEquals(1, cache.entryCount())
    }

    @Test
    fun retainOnlyDropsOtherVersionsAndKeepsThePendingKey() {
        val cache = cache(maxBytes = 100)

        cache.put("old", ByteArray(6))
        cache.retainOnly("new")

        assertNull(cache.get("old"))
        assertEquals(0, cache.sizeBytes())

        cache.put("new", ByteArray(6))
        assertTrue(cache.get("new")!!.size == 6)
    }

    @Test
    fun sampleSizeHonoursBothRenderedAxes() {
        assertEquals(1, heroSampleSize(1080, 1920, 1080, 1920))
        assertEquals(2, heroSampleSize(1080, 1920, 540, 960))
        assertEquals(2, heroSampleSize(1080, 1920, 400, 400))
        assertEquals(1, heroSampleSize(1080, 1920, 1080, 360))
        assertEquals(4, heroSampleSize(1080, 1920, 270, 480))
        assertEquals(1, heroSampleSize(1080, 1920, 0, 0))
        assertEquals(1, heroSampleSize(0, 0, 100, 100))
    }

    @Test
    fun responsiveHeightIsBoundedAndCappedForShortViewports() {
        assertEquals(220f, heroHeight(320.dp, 400.dp).value, 0.01f)
        assertEquals(360f, heroHeight(760.dp, 900.dp).value, 0.01f)
        assertEquals(360f, heroHeight(1080.dp, 2000.dp).value, 0.01f)

        val phone = heroHeight(360.dp, 900.dp)
        assertTrue(phone.value in 300f..330f)

        val smallPhone = heroHeight(320.dp, 640.dp)
        assertTrue(smallPhone.value in 220f..320f)

        val largeFont = heroHeight(320.dp, 640.dp, fontScale = 2f)
        assertEquals(308f, largeFont.value, 0.01f)
    }

    private fun cache(maxBytes: Int) = ByteBoundedLruCache<String, ByteArray>(maxBytes) { it.size }
}
