package com.example.rafiqalquran.data.quran

import java.io.InputStream

/**
 * Parses the published assets and refuses anything that does not match the canonical corpus.
 *
 * Validation is not a test-only concern: if a bundled asset were replaced or corrupted the app must
 * fail loudly instead of serving a damaged Quran. Every check below is an invariant of the corpus,
 * and all layout boundaries are taken from the published metadata, never hardcoded.
 */
object QuranContentLoader {

    fun load(textXml: InputStream, metadataXml: InputStream): QuranContent {
        val suras = parsing("the canonical text XML") { QuranXmlParsers.parseText(textXml) }
        val metadata = parsing("the Quran metadata XML") { QuranXmlParsers.parseMetadata(metadataXml) }
        return build(suras, metadata)
    }

    internal fun build(suras: List<ParsedSurah>, parsed: ParsedMetadata): QuranContent {
        val ayahs = flattenText(suras)
        val ordinals = HashMap<QuranReference, Int>(ayahs.size * 2)
        ayahs.forEachIndexed { index, ayah -> ordinals[ayah.reference] = index + 1 }

        val surahInfos = buildSurahInfos(suras, parsed, ordinals)
        val metadata = QuranMetadata(
            version = parsed.version,
            copyright = parsed.copyright,
            pages = buildSpans("page", parsed.pages, QuranCanonical.PAGE_COUNT, ordinals).immutableCopy(),
            juzs = buildSpans("juz", parsed.juzs, QuranCanonical.JUZ_COUNT, ordinals).immutableCopy(),
            hizbQuarters = buildSpans(
                "hizb quarter",
                parsed.quarters,
                QuranCanonical.HIZB_QUARTER_COUNT,
                ordinals,
            ).immutableCopy(),
            manzils = buildSpans("manzil", parsed.manzils, QuranCanonical.MANZIL_COUNT, ordinals).immutableCopy(),
            rukus = buildSpans("ruku", parsed.rukus, QuranCanonical.RUKU_COUNT, ordinals).immutableCopy(),
            sajdahs = buildSajdahs(parsed.sajdahs, ordinals).immutableCopy(),
        )
        return QuranContent(ayahs, surahInfos, metadata)
    }

    private fun flattenText(suras: List<ParsedSurah>): List<QuranAyah> {
        failUnless(suras.size == QuranCanonical.SURAH_COUNT) {
            "expected ${QuranCanonical.SURAH_COUNT} surahs in the canonical text, found ${suras.size}"
        }
        val ayahs = ArrayList<QuranAyah>(QuranCanonical.AYAH_COUNT)
        suras.forEachIndexed { index, sura ->
            failUnless(sura.index == index + 1) {
                "surah ${sura.index} appears out of order at position ${index + 1}"
            }
            failUnless(sura.ayahs.isNotEmpty()) { "surah ${sura.index} has no verses" }
            sura.ayahs.forEachIndexed { position, text ->
                failUnless(text.isNotEmpty()) { "surah ${sura.index} ayah ${position + 1} is empty" }
                ayahs.add(QuranAyah(sura.index, position + 1, text))
            }
        }
        failUnless(ayahs.size == QuranCanonical.AYAH_COUNT) {
            "expected ${QuranCanonical.AYAH_COUNT} verses, found ${ayahs.size}"
        }
        return ayahs
    }

    private fun buildSurahInfos(
        suras: List<ParsedSurah>,
        parsed: ParsedMetadata,
        ordinals: Map<QuranReference, Int>,
    ): List<SurahInfo> {
        failUnless(parsed.suras.size == QuranCanonical.SURAH_COUNT) {
            "expected ${QuranCanonical.SURAH_COUNT} surah entries in the metadata, " +
                "found ${parsed.suras.size}"
        }
        return parsed.suras.mapIndexed { index, info ->
            val text = suras[index]
            failUnless(info.index == text.index) {
                "metadata surah ${info.index} does not line up with text surah ${text.index}"
            }
            failUnless(info.ayahCount == text.ayahs.size) {
                "surah ${info.index}: metadata says ${info.ayahCount} verses, " +
                    "the text has ${text.ayahs.size}"
            }
            val derivedOffset = (ordinals[QuranReference(info.index, 1)] ?: fail("surah ${info.index} is missing from the text")) - 1
            failUnless(info.startOffset == derivedOffset) {
                "surah ${info.index}: metadata start offset ${info.startOffset} does not match " +
                    "the derived offset $derivedOffset"
            }
            SurahInfo(
                index = info.index,
                nameArabic = text.nameArabic,
                nameTransliteration = info.nameTransliteration,
                nameEnglish = info.nameEnglish,
                ayahCount = info.ayahCount,
                revelationType = when (info.revelationType.lowercase()) {
                    "meccan" -> RevelationType.MECCAN
                    "medinan" -> RevelationType.MEDINAN
                    else -> fail("surah ${info.index} has an unknown revelation type '${info.revelationType}'")
                },
                revelationOrder = info.revelationOrder,
                rukuCount = info.rukuCount,
            )
        }
    }

    private fun buildSpans(
        name: String,
        entries: List<ParsedRef>,
        expectedCount: Int,
        ordinals: Map<QuranReference, Int>,
    ): List<QuranSpan> {
        failUnless(entries.size == expectedCount) {
            "$name: expected $expectedCount entries, found ${entries.size}"
        }
        val starts = entries.mapIndexed { position, entry ->
            failUnless(entry.index == position + 1) {
                "$name ${entry.index} appears out of order at position ${position + 1}"
            }
            ordinals[entry.reference] ?: fail("$name ${entry.index} points at a missing verse ${entry.reference}")
        }
        failUnless(starts.first() == 1) { "$name numbering must begin at 1:1, found ${entries.first().reference}" }
        starts.zipWithNext().forEachIndexed { position, (current, next) ->
            failUnless(next > current) {
                "$name ${position + 2} starts at ordinal $next, which is not after ${position + 1} (ordinal $current)"
            }
        }
        return entries.mapIndexed { position, entry ->
            val count = if (position == entries.lastIndex) {
                QuranCanonical.AYAH_COUNT - starts[position] + 1
            } else {
                starts[position + 1] - starts[position]
            }
            failUnless(count > 0) { "$name ${entry.index} has an empty span" }
            QuranSpan(entry.index, entry.reference, count)
        }
    }

    private fun buildSajdahs(
        entries: List<ParsedSajdah>,
        ordinals: Map<QuranReference, Int>,
    ): List<Sajdah> {
        failUnless(entries.size == QuranCanonical.SAJDAH_COUNT) {
            "expected ${QuranCanonical.SAJDAH_COUNT} sajdahs, found ${entries.size}"
        }
        return entries.mapIndexed { position, entry ->
            failUnless(entry.index == position + 1) {
                "sajdah ${entry.index} appears out of order at position ${position + 1}"
            }
            failUnless(ordinals.containsKey(entry.reference)) {
                "sajdah ${entry.index} points at a missing verse ${entry.reference}"
            }
            Sajdah(
                index = entry.index,
                at = entry.reference,
                type = when (entry.type.lowercase()) {
                    "obligatory" -> SajdahType.OBLIGATORY
                    "recommended" -> SajdahType.RECOMMENDED
                    else -> fail("sajdah ${entry.index} has an unknown type '${entry.type}'")
                },
            )
        }
    }

    private fun <T> parsing(what: String, block: () -> T): T = try {
        block()
    } catch (error: QuranContentException) {
        throw error
    } catch (error: Exception) {
        throw QuranContentException("cannot parse $what", error)
    }

    private fun fail(message: String): Nothing = throw QuranContentException(message)

    private inline fun failUnless(condition: Boolean, message: () -> String) {
        if (!condition) fail(message())
    }
}
