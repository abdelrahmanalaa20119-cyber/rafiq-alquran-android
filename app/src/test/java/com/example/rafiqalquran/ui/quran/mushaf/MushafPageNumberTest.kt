package com.example.rafiqalquran.ui.quran.mushaf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ASCII and Arabic-Indic page input reach the same printed page. */
class MushafPageNumberTest {

    @Test
    fun asciiAndArabicIndicDigitsParseTheSamePage() {
        assertEquals(145, MushafPageNumber.parse("145"))
        assertEquals(145, MushafPageNumber.parse("١٤٥"))
        assertEquals(145, MushafPageNumber.parse("۱۴۵"))
        assertEquals(1, MushafPageNumber.parse("١"))
        assertEquals(604, MushafPageNumber.parse("٦٠٤"))
        assertEquals(604, MushafPageNumber.parse("۶۰۴"))
    }

    @Test
    fun leadingZerosAndSpacesAreNormalised() {
        assertEquals(7, MushafPageNumber.parse("007"))
        assertEquals(7, MushafPageNumber.parse("٠٠٧"))
        assertEquals(145, MushafPageNumber.parse(" ١٤٥ "))
    }

    @Test
    fun valuesOutsideThePrintedRangeAreRejected() {
        assertNull(MushafPageNumber.parse("0"))
        assertNull(MushafPageNumber.parse("٠"))
        assertNull(MushafPageNumber.parse("605"))
        assertNull(MushafPageNumber.parse("٦٠٥"))
        assertNull(MushafPageNumber.parse("9999"))
    }

    @Test
    fun emptyAndNonNumericInputIsRejected() {
        assertNull(MushafPageNumber.parse(""))
        assertNull(MushafPageNumber.parse("abc"))
        assertNull(MushafPageNumber.parse("صفحة"))
    }

    @Test
    fun theFieldKeepsOnlyDigitsFoldedToAscii() {
        assertEquals("145", MushafPageNumber.sanitizeInput("١٤٥"))
        assertEquals("145", MushafPageNumber.sanitizeInput("1a4b5"))
        assertEquals("145", MushafPageNumber.sanitizeInput("14567"))
        assertEquals("123", MushafPageNumber.sanitizeInput("١٢٣٤"))
        assertEquals("", MushafPageNumber.sanitizeInput("صفحة"))
    }
}
