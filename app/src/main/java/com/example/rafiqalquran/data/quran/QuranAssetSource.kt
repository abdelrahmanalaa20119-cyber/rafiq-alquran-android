package com.example.rafiqalquran.data.quran

import android.content.Context
import java.io.InputStream

/**
 * Where the canonical Quran files live.
 *
 * Kept as an interface so tests can feed the published bytes directly, and so the repository never
 * depends on a writable location: the assets are packaged inside the APK and are read-only by
 * construction.
 */
interface QuranAssetSource {
    fun openTextXml(): InputStream
    fun openMetadataXml(): InputStream
}

class AssetQuranAssetSource(private val context: Context) : QuranAssetSource {

    override fun openTextXml(): InputStream = context.assets.open(TEXT_ASSET_PATH)

    override fun openMetadataXml(): InputStream = context.assets.open(METADATA_ASSET_PATH)

    companion object {
        const val TEXT_ASSET_PATH = "quran/uthmani.xml"
        const val METADATA_ASSET_PATH = "quran/quran-data.xml"
        const val SOURCE_MANIFEST_ASSET_PATH = "quran/SOURCE.txt"
        const val FONT_ASSET_PATH = "fonts/AmiriQuran.ttf"
        const val FONT_LICENSE_ASSET_PATH = "fonts/AmiriQuran-OFL.txt"
    }
}
