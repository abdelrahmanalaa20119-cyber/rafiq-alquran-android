package com.example.rafiqalquran.data.prayer

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrayerLocationPrivacyTest {

    @Test
    fun manifestRequestsOnlyCoarseForegroundLocation() {
        val manifest = File("src/main/AndroidManifest.xml").readText()

        assertTrue(manifest.contains("android.permission.ACCESS_COARSE_LOCATION"))
        assertFalse(manifest.contains("android.permission.ACCESS_FINE_LOCATION"))
        assertFalse(manifest.contains("android.permission.ACCESS_BACKGROUND_LOCATION"))
        assertFalse(manifest.contains("ACCESS_LOCATION_EXTRA_COMMANDS"))
    }

    @Test
    fun locationProviderNeverMentionsFineOrBackgroundPermission() {
        val source = File(
            "src/main/java/com/example/rafiqalquran/data/prayer/DeviceLocationProvider.kt",
        ).readText()

        assertTrue(source.contains("ACCESS_COARSE_LOCATION"))
        assertFalse(source.contains("ACCESS_FINE_LOCATION"))
        assertFalse(source.contains("ACCESS_BACKGROUND_LOCATION"))
    }
}
