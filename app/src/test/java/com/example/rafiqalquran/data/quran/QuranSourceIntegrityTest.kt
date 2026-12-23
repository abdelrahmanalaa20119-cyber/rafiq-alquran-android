package com.example.rafiqalquran.data.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Pins the bundled bytes to the published artifacts.
 *
 * If any of these fail, the app is shipping Quran content that is not the audited original.
 */
@RunWith(RobolectricTestRunner::class)
class QuranSourceIntegrityTest {

    @Test
    fun canonicalTextIsThePublishedUthmaniVersion11() {
        assertEquals(
            "8c5aeae20363a98f6963720d29fce040ca8b56a8e75f8b564c257fce7f6d0417",
            QuranTestAssets.sha256(AssetQuranAssetSource.TEXT_ASSET_PATH),
        )
    }

    @Test
    fun metadataIsThePublishedVersion10() {
        assertEquals(
            "8867c1d88191472adec9db694b3cd9f135b1a2ef580574d32cf888dcb22c5c7a",
            QuranTestAssets.sha256(AssetQuranAssetSource.METADATA_ASSET_PATH),
        )
    }

    @Test
    fun fontIsThePublishedAmiriQuran1003() {
        assertEquals(
            "e2a47644762d16bdfb6d33e0d8db8c6ff30beae84150ef5a705316bbd829455c",
            QuranTestAssets.sha256(AssetQuranAssetSource.FONT_ASSET_PATH),
        )
    }

    @Test
    fun fontShipsWithItsOriginalOflLicense() {
        val license = QuranTestAssets.text(AssetQuranAssetSource.FONT_LICENSE_ASSET_PATH)
        assertTrue(license.contains("SIL OPEN FONT LICENSE Version 1.1"))
        assertTrue(license.contains("Amiri Project Authors"))
    }

    @Test
    fun canonicalTextKeepsItsCopyrightBlock() {
        val xml = QuranTestAssets.text(AssetQuranAssetSource.TEXT_ASSET_PATH)
        assertTrue(xml.contains("PLEASE DO NOT REMOVE OR CHANGE THIS COPYRIGHT BLOCK"))
        assertTrue(xml.contains("Tanzil Quran Text (Uthmani, Version 1.1)"))
        assertTrue(xml.contains("CHANGING IT IS NOT ALLOWED"))
        assertTrue(xml.contains("link is made to tanzil.net"))
    }

    @Test
    fun sourceManifestRecordsEverySourceWithItsChecksum() {
        val manifest = QuranTestAssets.text(AssetQuranAssetSource.SOURCE_MANIFEST_ASSET_PATH)
        assertTrue(manifest.contains("8c5aeae20363a98f6963720d29fce040ca8b56a8e75f8b564c257fce7f6d0417"))
        assertTrue(manifest.contains("8867c1d88191472adec9db694b3cd9f135b1a2ef580574d32cf888dcb22c5c7a"))
        assertTrue(manifest.contains("e2a47644762d16bdfb6d33e0d8db8c6ff30beae84150ef5a705316bbd829455c"))
        assertTrue(manifest.contains("https://tanzil.net"))
        assertTrue(manifest.contains("https://github.com/aliftype/amiri"))
        assertTrue(manifest.contains("Creative Commons Attribution 3.0"))
    }
}
