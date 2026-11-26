package com.moamen.pos

import com.moamen.pos.util.WhatsAppInvoiceSender
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WhatsAppInvoiceSenderTest {
    private fun n(raw: String) = WhatsAppInvoiceSender.normalizePhone(raw)

    @Test
    fun localNumberWithLeadingZeroGetsCountryCode() {
        assertEquals("201012345678", n("01012345678"))
    }

    @Test
    fun formattingCharactersAreStripped() {
        assertEquals("201012345678", n("+20 101 234 5678"))
        assertEquals("201012345678", n("0101-234-5678"))
        assertEquals("201012345678", n(" (010) 1234 5678 "))
    }

    @Test
    fun doubleZeroPrefixIsTreatedAsInternational() {
        assertEquals("201012345678", n("00201012345678"))
        assertEquals("966512345678", n("00966512345678"))
    }

    @Test
    fun plusPrefixedForeignNumberIsKept() {
        assertEquals("966512345678", n("+966512345678"))
    }

    @Test
    fun numberAlreadyStartingWithCountryCodeIsKept() {
        assertEquals("201012345678", n("201012345678"))
    }

    @Test
    fun numberWithoutLeadingZeroGetsCountryCode() {
        assertEquals("201012345678", n("1012345678"))
    }

    @Test
    fun arabicIndicDigitsAreSupported() {
        assertEquals("201012345678", n("٠١٠١٢٣٤٥٦٧٨"))
    }

    @Test
    fun blankOrGarbageOrTooLongReturnsNull() {
        assertNull(n(""))
        assertNull(n("   "))
        assertNull(n("abc"))
        assertNull(n("0123"))
        assertNull(n("+1234567890123456789"))
    }

    @Test
    fun messageWrapsReceiptInMonospaceBlock() {
        assertEquals("```\nسطر 1\nسطر 2\n```", WhatsAppInvoiceSender.buildMessage("سطر 1\nسطر 2\n\n"))
    }
}
