package com.example.rafiqalquran.data.quran

import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Guards the bundled page pack: every one of the 604 images must be present, correctly named, and
 * match the manifest's size, checksum and dimensions. A missing, renamed or re-compressed page fails
 * the build instead of shipping to a device.
 */
@RunWith(RobolectricTestRunner::class)
class MushafPagePackTest {

    private val assets = QuranTestAssets.context.assets

    @Test
    fun packContainsExactlyTheCanonicalPageNames() {
        val names = assets.list(MushafPageAssets.PAGES_DIRECTORY)?.sorted().orEmpty()
        val expected = (1..KfgqpcEdition.PAGE_COUNT).map { MushafPageAssets.fileName(it) }

        assertEquals("the pack must contain exactly 604 page images", KfgqpcEdition.PAGE_COUNT, names.size)
        assertEquals("page files must be zero-padded and contiguous 001…604", expected, names)
    }

    @Test
    fun everyPageMatchesTheManifestSizeChecksumAndDimensions() {
        val manifest = MushafManifestParser.parse(assets.open(MushafPageAssets.MANIFEST_ASSET_PATH))

        assertEquals(KfgqpcEdition.PAGE_COUNT, manifest.pageCount)
        assertEquals(MushafPageAssets.FORMAT, manifest.format)
        assertTrue("pack should be lossless WebP", manifest.compression == "lossless")
        assertEquals(300, manifest.dpi)

        var total = 0L
        for (entry in manifest.pages) {
            val bytes = assets.open(MushafPageAssets.assetPath(entry.page)).use { it.readBytes() }
            assertEquals("size of page ${entry.page}", entry.bytes, bytes.size.toLong())
            assertEquals("sha256 of page ${entry.page}", entry.sha256, sha256(bytes))
            val (width, height) = webpDimensions(bytes, entry.page)
            assertEquals("width of page ${entry.page}", entry.width, width)
            assertEquals("height of page ${entry.page}", entry.height, height)
            total += bytes.size
        }
        assertEquals("declared total bytes", manifest.totalBytes, total)
    }

    @Test
    fun everyPageHasTheSameAspectRatioAsTheEdition() {
        val manifest = MushafManifestParser.parse(assets.open(MushafPageAssets.MANIFEST_ASSET_PATH))
        for (entry in manifest.pages) {
            assertEquals("page ${entry.page} width", manifest.width, entry.width)
            assertEquals("page ${entry.page} height", manifest.height, entry.height)
        }
    }

    @Test
    fun manifestParserRejectsIncompleteOrMisnamedPacks() {
        val valid = assets.open(MushafPageAssets.MANIFEST_ASSET_PATH).use { it.readBytes().toString(Charsets.UTF_8) }

        assertRejected("wrong page count", valid.replace("\"pageCount\": 604", "\"pageCount\": 603"))
        assertRejected("wrong edition", valid.replace(KfgqpcEdition.ID, "tanzil:uthmani"))
        assertRejected("misnamed file", valid.replaceFirst("\"file\": \"001.webp\"", "\"file\": \"1.webp\""))

        val withoutChecksum = org.json.JSONObject(valid).apply {
            getJSONArray("pages").getJSONObject(0).remove("sha256")
        }.toString()
        assertRejected("missing checksum", withoutChecksum)
    }

    private fun assertRejected(what: String, json: String) {
        try {
            MushafManifestParser.parse(json)
        } catch (expected: MushafManifestException) {
            return
        }
        throw AssertionError("manifest parser accepted a pack with $what")
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** Reads WebP canvas dimensions from the file header without decoding pixels. */
    private fun webpDimensions(data: ByteArray, page: Int): Pair<Int, Int> {
        assertTrue("page $page is not RIFF/WEBP", data.size > 30 && String(data, 0, 4) == "RIFF" && String(data, 8, 4) == "WEBP")
        return when (String(data, 12, 4)) {
            "VP8X" -> {
                val w = 1 + (data[24].toInt() and 0xFF) + ((data[25].toInt() and 0xFF) shl 8) + ((data[26].toInt() and 0xFF) shl 16)
                val h = 1 + (data[27].toInt() and 0xFF) + ((data[28].toInt() and 0xFF) shl 8) + ((data[29].toInt() and 0xFF) shl 16)
                w to h
            }
            "VP8L" -> {
                assertEquals("page $page VP8L signature", 0x2F, data[20].toInt() and 0xFF)
                val bits = (data[21].toInt() and 0xFF) or
                    ((data[22].toInt() and 0xFF) shl 8) or
                    ((data[23].toInt() and 0xFF) shl 16) or
                    ((data[24].toInt() and 0xFF) shl 24)
                val w = 1 + (bits and 0x3FFF)
                val h = 1 + ((bits ushr 14) and 0x3FFF)
                w to h
            }
            else -> throw AssertionError("page $page has an unsupported WebP header")
        }
    }
}
