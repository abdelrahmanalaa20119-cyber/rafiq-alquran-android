package com.example.rafiqalquran.data.quran

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class QuranContentRepositoryTest {

    @Test
    fun contentIsLoadedOnceAndReused() {
        runBlocking {
            val source = CountingSource()
            val repository = QuranContentRepository(source)

            val first = repository.content()
            val second = repository.content()

            assertSame(first, second)
            assertEquals(1, source.textOpens.get())
            assertEquals(1, source.metadataOpens.get())
        }
    }

    @Test
    fun concurrentCallersShareASingleLoad() {
        runBlocking {
            val source = CountingSource()
            val repository = QuranContentRepository(source)

            val results = coroutineScope {
                (1..16).map { async { repository.content() } }.awaitAll()
            }

            assertTrue(results.all { it === results.first() })
            assertEquals(1, source.textOpens.get())
            assertEquals(1, source.metadataOpens.get())
        }
    }

    @Test
    fun loadedContentMatchesTheCanonicalCorpus() {
        runBlocking {
            val content = QuranContentRepository.from(QuranTestAssets.context).content()
            assertEquals(6236, content.ayahCount)
            assertEquals(114, content.surahCount)
            assertEquals(604, content.metadata.pages.size)
            assertEquals(39, content.ayah(1, 1)!!.text.length)
        }
    }

    @Test
    fun handedOutCollectionsAreReadOnly() {
        runBlocking {
            val content = QuranContentRepository.from(QuranTestAssets.context).content()

            @Suppress("UNCHECKED_CAST")
            val ayahs = content.ayahs as MutableList<QuranAyah>
            assertThrows(UnsupportedOperationException::class.java) { ayahs.clear() }

            @Suppress("UNCHECKED_CAST")
            val surahAyahs = content.ayahsOf(1) as MutableList<QuranAyah>
            assertThrows(UnsupportedOperationException::class.java) { surahAyahs.removeAt(0) }

            @Suppress("UNCHECKED_CAST")
            val pages = content.metadata.pages as MutableList<QuranSpan>
            assertThrows(UnsupportedOperationException::class.java) { pages.clear() }

            @Suppress("UNCHECKED_CAST")
            val surahs = content.surahs as MutableList<SurahInfo>
            assertThrows(UnsupportedOperationException::class.java) { surahs.clear() }
        }
    }

    @Test
    fun lookupsReturnTheExpectedStructure() {
        runBlocking {
            val content = QuranContentRepository.from(QuranTestAssets.context).content()

            assertEquals(1, content.ordinalOf(QuranReference(1, 1)))
            assertEquals(8, content.ordinalOf(QuranReference(2, 1)))
            assertEquals(6236, content.ordinalOf(QuranReference(114, 6)))
            assertEquals(QuranReference(2, 255), content.referenceAt(262))

            assertEquals(1, content.tanzilMetadataPageOf(QuranReference(1, 1))?.index)
            assertEquals(604, content.tanzilMetadataPageOf(QuranReference(114, 6))?.index)
            assertEquals(30, content.juzOf(QuranReference(114, 6))?.index)
            assertEquals(240, content.hizbQuarterOf(QuranReference(114, 6))?.index)
            assertEquals(7, content.manzilOf(QuranReference(114, 6))?.index)
            assertEquals(556, content.rukuOf(QuranReference(114, 6))?.index)

            assertNull(content.ayah(1, 8))
            assertNull(content.ayah(0, 0))
            assertNull(content.tanzilMetadataPageOf(QuranReference(1, 0)))
            assertNull(content.ayahsOf(115).firstOrNull())
        }
    }

    @Test
    fun ayahsOfReturnsOnlyThatSurah() {
        runBlocking {
            val content = QuranContentRepository.from(QuranTestAssets.context).content()
            val ayahs = content.ayahsOf(112)
            assertEquals(4, ayahs.size)
            assertTrue(ayahs.all { it.surah == 112 })
            assertNotNull(ayahs.first().text)
        }
    }

    @Test
    fun aCorruptAssetFailsLoudly() {
        runBlocking {
            val broken = QuranContentRepository(
                object : QuranAssetSource {
                    override fun openTextXml(): InputStream =
                        ByteArrayInputStream("<quran><sura index=\"1\"><aya index=\"1\" text=\"x\"/></sura></quran>".toByteArray())

                    override fun openMetadataXml(): InputStream =
                        ByteArrayInputStream(QuranTestAssets.bytes(AssetQuranAssetSource.METADATA_ASSET_PATH))
                },
            )
            assertThrows(QuranContentException::class.java) { runBlocking { broken.content() } }
        }
    }

    private class CountingSource : QuranAssetSource {
        val textOpens = AtomicInteger()
        val metadataOpens = AtomicInteger()

        private val textBytes = QuranTestAssets.bytes(AssetQuranAssetSource.TEXT_ASSET_PATH)
        private val metadataBytes = QuranTestAssets.bytes(AssetQuranAssetSource.METADATA_ASSET_PATH)

        override fun openTextXml(): InputStream {
            textOpens.incrementAndGet()
            return ByteArrayInputStream(textBytes)
        }

        override fun openMetadataXml(): InputStream {
            metadataOpens.incrementAndGet()
            return ByteArrayInputStream(metadataBytes)
        }
    }
}
