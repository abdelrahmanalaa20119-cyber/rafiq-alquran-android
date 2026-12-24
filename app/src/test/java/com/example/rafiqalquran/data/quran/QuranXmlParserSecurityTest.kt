package com.example.rafiqalquran.data.quran

import java.io.ByteArrayInputStream
import java.io.File
import java.lang.reflect.Proxy
import java.nio.file.Files
import javax.xml.parsers.SAXParser
import javax.xml.parsers.SAXParserFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.xml.sax.Parser
import org.xml.sax.SAXException
import org.xml.sax.SAXNotRecognizedException
import org.xml.sax.SAXNotSupportedException
import org.xml.sax.XMLReader

/**
 * Proves that the Quran XML parsing is fail-closed.
 *
 * These run against the JDK parser, which implements every control the code asks for. Android's
 * Expat parser implements fewer of them, and there the DTD rejection in the lexical handler and the
 * rejecting entity resolver are the controls that hold; both are installed unconditionally and are
 * exercised here as well.
 */
@Suppress("DEPRECATION")
class QuranXmlParserSecurityTest {

    private fun parse(payload: String): List<ParsedSurah> =
        QuranXmlParsers.parseText(ByteArrayInputStream(payload.toByteArray()))

    private fun assertRejected(payload: String) {
        val error = assertThrows(QuranContentException::class.java) { parse(payload) }
        assertNotNull("the failure must be reported as a QuranContentException", error)
    }

    // 1. The bundled canonical asset still parses.
    @Test
    fun bundledTanzilTextStillParses() {
        val file = File("src/main/assets/quran/uthmani.xml")
        assertTrue("asset not found at ${file.absolutePath}", file.isFile)
        val suras = QuranXmlParsers.parseText(file.inputStream())
        assertEquals(114, suras.size)
        assertEquals(6236, suras.sumOf { it.ayahs.size })
        assertEquals("الفاتحة", suras.first().nameArabic)
    }

    @Test
    fun bundledMetadataStillParses() {
        val file = File("src/main/assets/quran/quran-data.xml")
        assertTrue("asset not found at ${file.absolutePath}", file.isFile)
        val metadata = QuranXmlParsers.parseMetadata(file.inputStream())
        assertEquals("1.0", metadata.version)
        assertEquals(604, metadata.pages.size)
        assertEquals(30, metadata.juzs.size)
    }

    // 2. A DOCTYPE declaration is rejected outright.
    @Test
    fun doctypeDeclarationIsRejected() {
        assertRejected(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <!DOCTYPE quran>
            <quran><sura index="1" name="x"><aya index="1" text="y"/></sura></quran>
            """.trimIndent(),
        )
    }

    // 3. An external general entity is rejected.
    @Test
    fun externalGeneralEntityIsRejected() {
        assertRejected(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <!DOCTYPE quran [<!ENTITY xxe SYSTEM "file:///etc/hostname">]>
            <quran><sura index="1" name="x"><aya index="1" text="&xxe;"/></sura></quran>
            """.trimIndent(),
        )
    }

    // 4. An external parameter entity is rejected.
    @Test
    fun externalParameterEntityIsRejected() {
        assertRejected(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <!DOCTYPE quran [<!ENTITY % pe SYSTEM "file:///etc/hostname"> %pe;]>
            <quran><sura index="1" name="x"><aya index="1" text="y"/></sura></quran>
            """.trimIndent(),
        )
    }

    // 5. Internal entity expansion is impossible because no DTD is accepted at all.
    @Test
    fun internalEntityExpansionIsRejected() {
        assertRejected(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <!DOCTYPE quran [
              <!ENTITY a "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa">
              <!ENTITY b "&a;&a;&a;&a;&a;&a;&a;&a;&a;&a;">
              <!ENTITY c "&b;&b;&b;&b;&b;&b;&b;&b;&b;&b;">
              <!ENTITY d "&c;&c;&c;&c;&c;&c;&c;&c;&c;&c;">
            ]>
            <quran><sura index="1" name="x"><aya index="1" text="&d;"/></sura></quran>
            """.trimIndent(),
        )
    }

    // 6. External file resolution is never performed, proved with a local sentinel.
    @Test
    fun externalFileIsNeverRead() {
        val sentinel = Files.createTempFile("rafiq-xxe-sentinel", ".txt")
        val marker = "SENTINEL-${System.nanoTime()}-MUST-NOT-BE-READ"
        try {
            Files.write(sentinel, "<!ENTITY leaked \"$marker\">".toByteArray())
            val payload = """
                <?xml version="1.0" encoding="utf-8"?>
                <!DOCTYPE quran [<!ENTITY leaked SYSTEM "${sentinel.toUri()}">]>
                <quran><sura index="1" name="x"><aya index="1" text="&leaked;"/></sura></quran>
            """.trimIndent()

            val error = assertThrows(QuranContentException::class.java) { parse(payload) }

            var cause: Throwable? = error
            while (cause != null) {
                assertFalse(
                    "the sentinel content must never reach the error",
                    cause.message.orEmpty().contains(marker),
                )
                cause = cause.cause
            }
            assertEquals(
                "the sentinel file must be untouched",
                "<!ENTITY leaked \"$marker\">",
                Files.readString(sentinel),
            )
        } finally {
            Files.deleteIfExists(sentinel)
        }
    }

    @Test
    fun everyReaderRefusesExternalResolutionByConstruction() {
        val reader = QuranXmlParsers.newSecureXmlReader()
        assertNotNull("a reader without an entity resolver could resolve anything", reader.entityResolver)
        assertThrows(SAXException::class.java) {
            reader.entityResolver.resolveEntity(null, "file:///etc/hostname")
        }
        assertThrows(SAXException::class.java) {
            reader.entityResolver.resolveEntity("-//X//Y//EN", "https://example.invalid/evil.dtd")
        }
    }

    @Test
    fun secureFeaturesAreReportedAsApplied() {
        val reader = QuranXmlParsers.newSecureXmlReader()
        assertEquals(
            "secure processing",
            true,
            reader.getFeature("http://javax.xml.XMLConstants/feature/secure-processing"),
        )
        assertEquals(
            "external general entities",
            false,
            reader.getFeature("http://xml.org/sax/features/external-general-entities"),
        )
        assertEquals(
            "external parameter entities",
            false,
            reader.getFeature("http://xml.org/sax/features/external-parameter-entities"),
        )
        assertEquals(
            "external DTD loading",
            false,
            reader.getFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd"),
        )
        assertEquals(
            "DOCTYPE declarations",
            true,
            reader.getFeature("http://apache.org/xml/features/disallow-doctype-decl"),
        )
    }

    // 7. A mandatory control that cannot be installed fails closed.
    @Test
    fun unattainableDoctypeRejectionFailsClosed() {
        val reader = fakeReader(
            onSetFeature = { name, _ -> throw SAXNotRecognizedException(name) },
            onGetFeature = { name -> throw SAXNotRecognizedException(name) },
            onSetProperty = { name, _ -> throw SAXNotSupportedException(name) },
        )

        val error = assertThrows(QuranContentException::class.java) {
            QuranXmlParsers.newSecureXmlReader(StubFactory(reader))
        }
        assertTrue(
            "the failure must name the control that could not be installed: ${error.message}",
            error.message.orEmpty().contains("DOCTYPE"),
        )
    }

    @Test
    fun aControlThatIsAcceptedButNotAppliedFailsClosed() {
        val requested = HashMap<String, Boolean>()
        val reader = fakeReader(
            onSetFeature = { name, value -> requested[name] = value },
            // Accepts the setting, then reports the opposite: exactly the silent failure the old
            // runCatching-based configuration could not detect.
            onGetFeature = { name -> !(requested[name] ?: false) },
            onSetProperty = { _, _ -> },
        )

        val error = assertThrows(QuranContentException::class.java) {
            QuranXmlParsers.newSecureXmlReader(StubFactory(reader))
        }
        assertTrue(
            "the failure must name the control that was not applied: ${error.message}",
            error.message.orEmpty().contains("did not apply"),
        )
    }

    private class StubFactory(private val reader: XMLReader) : SAXParserFactory() {

        override fun setFeature(name: String?, value: Boolean) {
            throw SAXNotRecognizedException(name)
        }

        override fun getFeature(name: String?): Boolean = throw SAXNotRecognizedException(name)

        override fun newSAXParser(): SAXParser = object : SAXParser() {
            override fun getXMLReader(): XMLReader = reader

            override fun getParser(): Parser = throw UnsupportedOperationException("unused in this test")

            override fun getProperty(name: String?): Any = throw SAXNotRecognizedException(name)

            override fun setProperty(name: String?, value: Any?) {
                throw SAXNotRecognizedException(name)
            }

            override fun isNamespaceAware(): Boolean = false

            override fun isValidating(): Boolean = false
        }
    }

    private fun fakeReader(
        onSetFeature: (String, Boolean) -> Unit,
        onGetFeature: (String) -> Boolean,
        onSetProperty: (String, Any) -> Unit,
    ): XMLReader = Proxy.newProxyInstance(
        XMLReader::class.java.classLoader,
        arrayOf(XMLReader::class.java),
    ) { _, method, arguments ->
        when (method.name) {
            "setFeature" -> {
                onSetFeature(arguments[0] as String, arguments[1] as Boolean)
                null
            }

            "getFeature" -> onGetFeature(arguments[0] as String)
            "setProperty" -> {
                onSetProperty(arguments[0] as String, arguments[1] as Any)
                null
            }

            "setEntityResolver", "setContentHandler", "setErrorHandler" -> null
            else -> null
        }
    } as XMLReader
}
