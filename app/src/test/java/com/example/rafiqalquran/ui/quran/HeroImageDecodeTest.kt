package com.example.rafiqalquran.ui.quran

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** Verifies the real bundled hero reports its actual allocation and downsamples to the target. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HeroImageDecodeTest {

    @Test
    fun realHeroIsDownsampledAndReportsAllocationBytes() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val hero = decodeHero(context, targetWidth = 400, targetHeight = 400)

        assertNotNull("the bundled hero must decode", hero)
        val image = hero!!.image
        assertTrue("sample size must reduce the 1080-wide source", image.width < 1080)
        assertTrue("allocation must be positive", hero.allocationBytes > 0)
        assertTrue(
            "allocation must cover the rendered pixels",
            hero.allocationBytes >= image.width * image.height * 4,
        )
        assertTrue(
            "allocation must fit the one-slot budget",
            hero.allocationBytes <= HeroCacheBudgetBytes,
        )
        assertEquals(10 * 1024 * 1024, HeroCacheBudgetBytes)
    }
}
