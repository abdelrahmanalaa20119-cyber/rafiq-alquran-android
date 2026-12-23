package com.example.rafiqalquran.data.quran

import java.awt.Font
import java.awt.font.FontRenderContext
import java.awt.font.TextLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Verifies that the bundled Amiri Quran font can actually draw the canonical text.
 *
 * The font is exercised through the JDK font engine, so the check covers real cmap coverage and
 * real Arabic shaping rather than a byte-level guess.
 */
@RunWith(RobolectricTestRunner::class)
class AmiriQuranFontTest {

    private companion object {
        val RENDER_CONTEXT = FontRenderContext(null, true, true)
    }

    private val content: QuranContent get() = QuranTestAssets.content

    private val font: Font by lazy {
        val bytes = QuranTestAssets.bytes(AssetQuranAssetSource.FONT_ASSET_PATH)
        Font.createFont(Font.TRUETYPE_FONT, bytes.inputStream())
    }

    @Test
    fun coversEveryCodepointUsedByTheCanonicalText() {
        val codepoints = content.ayahs.flatMap { ayah -> ayah.text.map { it.code } }.distinct().sorted()
        assertTrue(codepoints.size >= 60)
        val missing = codepoints.filter { font.canDisplay(it).not() }
        assertEquals("codepoints the font cannot display", emptyList<Int>(), missing)
    }

    @Test
    fun rendersRepresentativeAyahsWithoutMissingGlyphs() {
        val samples = mapOf(
            "basmala with tatweel and superscript alef" to content.ayah(1, 1)!!.text,
            "stacked diacritics" to content.ayah(2, 1)!!.text,
            "pause marks" to content.ayah(2, 2)!!.text,
            "sajdah sign" to content.ayah(7, 206)!!.text,
            "dense marks" to content.ayah(2, 255)!!.text,
            "last verse of the corpus" to content.ayah(114, 6)!!.text,
        )
        samples.forEach { (label, text) ->
            assertEquals("$label: undisplayable character", -1, font.canDisplayUpTo(text))
            val glyphs = shapedGlyphs(text)
            assertTrue("$label: no glyphs", glyphs.numGlyphs > 0)
            (0 until glyphs.numGlyphs).forEach { index ->
                assertNotEquals("$label: missing glyph at $index", 0, glyphs.getGlyphCode(index))
            }
            val layout = TextLayout(text, font.deriveFont(48f), RENDER_CONTEXT)
            assertTrue("$label: zero advance", layout.advance > 0f)
        }
    }

    @Test
    fun representativeAyahsActuallyContainTheMarksTheyClaim() {
        val basmala = content.ayah(1, 1)!!.text
        assertTrue(basmala.contains('\u0670'))
        assertTrue(basmala.contains('\u0640'))

        assertTrue(content.ayah(2, 2)!!.text.count { it in '\u06D6'..'\u06ED' } > 0)
        assertTrue(content.ayah(7, 206)!!.text.contains('\u06E9'))
        assertTrue(content.ayah(2, 1)!!.text.contains('\u0653'))
    }

    @Test
    fun shapingCombinesArabicLettersIntoFewerGlyphs() {
        val text = content.ayah(1, 1)!!.text
        val glyphs = shapedGlyphs(text)
        assertTrue(
            "expected ligature formation (${glyphs.numGlyphs} glyphs for ${text.length} chars)",
            glyphs.numGlyphs < text.length,
        )
    }

    private fun shapedGlyphs(text: String): java.awt.font.GlyphVector {
        val chars = text.toCharArray()
        return font.layoutGlyphVector(RENDER_CONTEXT, chars, 0, chars.size, Font.LAYOUT_RIGHT_TO_LEFT)
    }

    @Test
    fun fontFileIsNotSubsetOrRenamed() {
        assertEquals("Amiri Quran", font.family)
        assertTrue("the bundled font looks subset", font.numGlyphs > 500)
        val bytes = QuranTestAssets.bytes(AssetQuranAssetSource.FONT_ASSET_PATH)
        assertEquals(
            "e2a47644762d16bdfb6d33e0d8db8c6ff30beae84150ef5a705316bbd829455c",
            QuranTestAssets.sha256(bytes),
        )
        assertFalse(bytes.isEmpty())
    }
}
