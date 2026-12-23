package com.example.rafiqalquran.data.quran

import java.io.InputStream
import javax.xml.parsers.SAXParser
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler

internal data class ParsedSurah(
    val index: Int,
    val nameArabic: String,
    val ayahs: List<String>,
)

internal data class ParsedSurahInfo(
    val index: Int,
    val ayahCount: Int,
    val startOffset: Int,
    val nameArabic: String,
    val nameTransliteration: String,
    val nameEnglish: String,
    val revelationType: String,
    val revelationOrder: Int,
    val rukuCount: Int,
)

internal data class ParsedRef(val index: Int, val reference: QuranReference)

internal data class ParsedSajdah(val index: Int, val reference: QuranReference, val type: String)

internal data class ParsedMetadata(
    val version: String,
    val copyright: String,
    val suras: List<ParsedSurahInfo>,
    val juzs: List<ParsedRef>,
    val quarters: List<ParsedRef>,
    val manzils: List<ParsedRef>,
    val rukus: List<ParsedRef>,
    val pages: List<ParsedRef>,
    val sajdahs: List<ParsedSajdah>,
)

/**
 * Parsers for the two published Tanzil files.
 *
 * They read the attributes they need and never rewrite, normalise or reorder text: the strings that
 * reach the app are exactly the ones in the published XML.
 */
internal object QuranXmlParsers {

    fun parseText(input: InputStream): List<ParsedSurah> {
        val handler = TextHandler()
        newParser().parse(input, handler)
        return handler.suras
    }

    fun parseMetadata(input: InputStream): ParsedMetadata {
        val handler = MetadataHandler()
        newParser().parse(input, handler)
        return ParsedMetadata(
            version = handler.rootVersion ?: "",
            copyright = handler.rootCopyright ?: "",
            suras = handler.suras,
            juzs = handler.juzs,
            quarters = handler.quarters,
            manzils = handler.manzils,
            rukus = handler.rukus,
            pages = handler.pages,
            sajdahs = handler.sajdahs,
        )
    }

    private fun newParser(): SAXParser {
        val factory = SAXParserFactory.newInstance()
        factory.isNamespaceAware = false
        // The published files have no DTD; refusing external entities keeps a tampered asset from
        // reaching outside the APK.
        runCatching { factory.setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        runCatching {
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
        }
        return factory.newSAXParser()
    }

    private fun Attributes.required(name: String, element: String): String =
        getValue(name) ?: throw QuranContentException("$element is missing the '$name' attribute")

    private fun Attributes.requiredInt(name: String, element: String): Int =
        required(name, element).toIntOrNull()
            ?: throw QuranContentException("$element has a non-numeric '$name' attribute")

    private class TextHandler : DefaultHandler() {
        val suras = mutableListOf<ParsedSurah>()
        private var index = 0
        private var name = ""
        private val ayahs = mutableListOf<String>()

        override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes) {
            when (qName) {
                "sura" -> {
                    index = attributes.requiredInt("index", "sura")
                    name = attributes.required("name", "sura")
                    ayahs.clear()
                }

                "aya" -> ayahs.add(attributes.required("text", "aya"))
            }
        }

        override fun endElement(uri: String?, localName: String?, qName: String) {
            if (qName == "sura") {
                suras.add(ParsedSurah(index, name, ayahs.toList()))
                ayahs.clear()
            }
        }
    }

    private class MetadataHandler : DefaultHandler() {
        val suras = mutableListOf<ParsedSurahInfo>()
        val juzs = mutableListOf<ParsedRef>()
        val quarters = mutableListOf<ParsedRef>()
        val manzils = mutableListOf<ParsedRef>()
        val rukus = mutableListOf<ParsedRef>()
        val pages = mutableListOf<ParsedRef>()
        val sajdahs = mutableListOf<ParsedSajdah>()
        var rootVersion: String? = null
        var rootCopyright: String? = null

        override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes) {
            when (qName) {
                "quran" -> {
                    rootVersion = attributes.getValue("version")
                    rootCopyright = attributes.getValue("copyright")
                }

                "sura" -> suras.add(
                    ParsedSurahInfo(
                        index = attributes.requiredInt("index", "sura"),
                        ayahCount = attributes.requiredInt("ayas", "sura"),
                        startOffset = attributes.requiredInt("start", "sura"),
                        nameArabic = attributes.required("name", "sura"),
                        nameTransliteration = attributes.required("tname", "sura"),
                        nameEnglish = attributes.required("ename", "sura"),
                        revelationType = attributes.required("type", "sura"),
                        revelationOrder = attributes.requiredInt("order", "sura"),
                        rukuCount = attributes.requiredInt("rukus", "sura"),
                    ),
                )

                "juz" -> juzs.add(attributes.parsedRef(qName))
                "quarter" -> quarters.add(attributes.parsedRef(qName))
                "manzil" -> manzils.add(attributes.parsedRef(qName))
                "ruku" -> rukus.add(attributes.parsedRef(qName))
                "page" -> pages.add(attributes.parsedRef(qName))
                "sajda" -> sajdahs.add(
                    ParsedSajdah(
                        index = attributes.requiredInt("index", qName),
                        reference = attributes.reference(qName),
                        type = attributes.required("type", qName),
                    ),
                )
            }
        }

        private fun Attributes.reference(element: String): QuranReference =
            QuranReference(requiredInt("sura", element), requiredInt("aya", element))

        private fun Attributes.parsedRef(element: String): ParsedRef =
            ParsedRef(requiredInt("index", element), reference(element))
    }
}
