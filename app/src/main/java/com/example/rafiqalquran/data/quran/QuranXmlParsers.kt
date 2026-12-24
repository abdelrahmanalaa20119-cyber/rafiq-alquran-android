package com.example.rafiqalquran.data.quran

import java.io.InputStream
import javax.xml.XMLConstants
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.EntityResolver
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.SAXNotRecognizedException
import org.xml.sax.SAXNotSupportedException
import org.xml.sax.XMLReader
import org.xml.sax.ext.LexicalHandler
import org.xml.sax.helpers.DefaultHandler

private const val FEATURE_EXTERNAL_GENERAL_ENTITIES =
    "http://xml.org/sax/features/external-general-entities"
private const val FEATURE_EXTERNAL_PARAMETER_ENTITIES =
    "http://xml.org/sax/features/external-parameter-entities"
private const val FEATURE_LOAD_EXTERNAL_DTD =
    "http://apache.org/xml/features/nonvalidating/load-external-dtd"
private const val FEATURE_DISALLOW_DOCTYPE =
    "http://apache.org/xml/features/disallow-doctype-decl"
private const val FEATURE_XINCLUDE = "http://apache.org/xml/features/xinclude"
private const val PROPERTY_LEXICAL_HANDLER = "http://xml.org/sax/properties/lexical-handler"

/**
 * Hardening controls applied to both the factory and the reader.
 *
 * The Apache/Xerces-only ones do not exist on Android's Expat parser, where the DTD rejection and
 * the entity resolver below are the controls that actually hold.
 */
private val HARDENING_FEATURES = listOf(
    XMLConstants.FEATURE_SECURE_PROCESSING to true,
    FEATURE_DISALLOW_DOCTYPE to true,
    FEATURE_EXTERNAL_GENERAL_ENTITIES to false,
    FEATURE_EXTERNAL_PARAMETER_ENTITIES to false,
    FEATURE_LOAD_EXTERNAL_DTD to false,
    FEATURE_XINCLUDE to false,
)

/** Refuses every external entity, whatever the parser would otherwise have done. */
private object RejectingEntityResolver : EntityResolver {
    override fun resolveEntity(publicId: String?, systemId: String?): InputSource = throw SAXException(
        "external entity resolution is not allowed while reading the Quran assets",
    )
}

/** Refuses any DTD, which also makes internal entity expansion impossible. */
private object DtdRejectingLexicalHandler : LexicalHandler {
    override fun startDTD(name: String?, publicId: String?, systemId: String?) {
        throw SAXException("DOCTYPE declarations are not allowed in the Quran assets")
    }

    override fun endDTD() = Unit

    override fun startEntity(name: String?) = Unit

    override fun endEntity(name: String?) = Unit

    override fun startCDATA() = Unit

    override fun endCDATA() = Unit

    override fun comment(ch: CharArray?, start: Int, length: Int) = Unit
}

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
 *
 * Parsing is fail-closed. The assets are packaged, but a replaced or tampered asset must not be able
 * to reach the file system or the network, so every hardening control the platform offers is applied
 * and verified, and two controls that do not depend on the platform are always installed: a DTD
 * rejection in the lexical handler and an entity resolver that refuses every request. When a
 * mandatory control cannot be installed or cannot be verified, parsing is refused rather than
 * performed insecurely.
 */
internal object QuranXmlParsers {

    fun parseText(input: InputStream): List<ParsedSurah> {
        val handler = TextHandler()
        parse(input, handler)
        return handler.suras
    }

    fun parseMetadata(input: InputStream): ParsedMetadata {
        val handler = MetadataHandler()
        parse(input, handler)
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

    private fun parse(input: InputStream, handler: DefaultHandler) {
        val reader = newSecureXmlReader()
        reader.contentHandler = handler
        reader.errorHandler = handler
        try {
            // No system identifier is supplied, so a relative reference has nothing to resolve to.
            reader.parse(InputSource(input))
        } catch (error: QuranContentException) {
            throw error
        } catch (error: Exception) {
            throw QuranContentException("the bundled XML could not be parsed safely", error)
        }
    }

    /**
     * Builds a reader that cannot resolve anything external, or refuses to build one.
     *
     * [factory] is injectable so the refusal paths can be tested without a hostile parser.
     */
    internal fun newSecureXmlReader(factory: SAXParserFactory = SAXParserFactory.newInstance()): XMLReader {
        factory.isNamespaceAware = false
        factory.isValidating = false

        val reader = try {
            factory.newSAXParser().xmlReader
        } catch (error: Exception) {
            throw QuranContentException("cannot create an XML parser", error)
        }

        HARDENING_FEATURES.forEach { (name, value) -> applyFeature(factory, reader, name, value) }

        reader.entityResolver = RejectingEntityResolver
        try {
            reader.setProperty(PROPERTY_LEXICAL_HANDLER, DtdRejectingLexicalHandler)
        } catch (error: Exception) {
            throw QuranContentException(
                "this XML parser offers no way to reject DOCTYPE declarations, so it cannot be used",
                error,
            )
        }
        return reader
    }

    /**
     * Applies one hardening feature and verifies that it took effect.
     *
     * A parser that accepts a control and then reports a different value is treated as untrustworthy
     * and the parse is refused: the app never assumes a control is in place because it asked for it.
     */
    private fun applyFeature(factory: SAXParserFactory, reader: XMLReader, name: String, value: Boolean) {
        val acceptedByFactory = trySetFeature { factory.setFeature(name, value) }
        val acceptedByReader = trySetFeature { reader.setFeature(name, value) }
        val reported = try {
            reader.getFeature(name)
        } catch (error: Exception) {
            null
        }

        if (acceptedByFactory || acceptedByReader) {
            if (reported == null) {
                throw QuranContentException("the XML parser accepted '$name' but cannot report its value")
            }
            if (reported != value) {
                throw QuranContentException("the XML parser did not apply '$name'")
            }
            return
        }
        // The platform does not implement this control at all. The DTD rejection and the entity
        // resolver cover it, but a parser that reports the unsafe value is still refused.
        if (reported != null && reported != value) {
            throw QuranContentException("the XML parser refuses to configure '$name'")
        }
    }

    private inline fun trySetFeature(set: () -> Unit): Boolean = try {
        set()
        true
    } catch (error: SAXNotRecognizedException) {
        false
    } catch (error: SAXNotSupportedException) {
        false
    } catch (error: RuntimeException) {
        false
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
