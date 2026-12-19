package com.mcpay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpiQrBuilderTest {

    @Test
    fun validId_returnsExactPayloadString() {
        val upiId = "user@barodampay"
        val expected = "upi://pay?pa=user%40barodampay&cu=INR"
        assertEquals(expected, buildUpiQrPayload(upiId))
    }

    @Test
    fun atSymbol_isEncodedCorrectly() {
        val payload = buildUpiQrPayload("9999999999@ybl")
        assertEquals("upi://pay?pa=9999999999%40ybl&cu=INR", payload)
    }

    @Test
    fun spaces_areEncodedCorrectly() {
        val payload = buildUpiQrPayload("alice smith@okaxis")
        assertEquals("upi://pay?pa=alice%20smith%40okaxis&cu=INR", payload)
    }

    @Test
    fun blankOrWhitespace_returnsNull() {
        assertNull(buildUpiQrPayload(""))
        assertNull(buildUpiQrPayload("   "))
        assertNull(buildUpiQrPayload("\t\n"))
    }

    @Test
    fun idWithoutAtSymbol_returnsNull() {
        assertNull(buildUpiQrPayload("alice123"))
        assertNull(buildUpiQrPayload("9999999999"))
    }

    @Test
    fun idStartingOrEndingWithAtSymbol_returnsNull() {
        assertNull(buildUpiQrPayload("@okaxis"))
        assertNull(buildUpiQrPayload("alice@"))
        assertNull(buildUpiQrPayload("@"))
    }

    @Test
    fun idWithMultipleAtSymbols_returnsNull() {
        assertNull(buildUpiQrPayload("alice@bob@icici"))
    }

    // ─── Polish Item 7: Amount in buildUpiQrPayload ───

    @Test
    fun withAmount_wholeRupees_formatsWithTwoDecimals() {
        val payload = buildUpiQrPayload("merchant@upi", 25000L)
        assertEquals("upi://pay?pa=merchant%40upi&cu=INR&am=250.00", payload)
    }

    @Test
    fun withAmount_withPaise_formatsCorrectly() {
        val payload = buildUpiQrPayload("user@barodampay", 25050L)
        assertEquals("upi://pay?pa=user%40barodampay&cu=INR&am=250.50", payload)
    }

    @Test
    fun withAmount_oneRupee_formatsCorrectly() {
        val payload = buildUpiQrPayload("user@okhdfcbank", 100L)
        assertEquals("upi://pay?pa=user%40okhdfcbank&cu=INR&am=1.00", payload)
    }

    @Test
    fun withAmount_largeAmount_formatsCorrectly() {
        val payload = buildUpiQrPayload("user@okhdfcbank", 1000000000L) // 10,000,000 Rs
        assertEquals("upi://pay?pa=user%40okhdfcbank&cu=INR&am=10000000.00", payload)
    }

    @Test
    fun withAmount_zeroOrNegative_isTreatedAsNoAmount() {
        val zero = buildUpiQrPayload("user@upi", 0L)
        assertEquals("upi://pay?pa=user%40upi&cu=INR", zero)

        val negative = buildUpiQrPayload("user@upi", -5000L)
        assertEquals("upi://pay?pa=user%40upi&cu=INR", negative)
    }

    @Test
    fun withAmount_invalidUpiId_returnsNull() {
        assertNull(buildUpiQrPayload("invalid", 25000L))
        assertNull(buildUpiQrPayload("", 25000L))
        assertNull(buildUpiQrPayload("@handle", 25000L))
    }

    // ─── Polish Item 7: parseTypedAmountToPaise ───

    @Test
    fun parseTypedAmountToPaise_validExamples() {
        assertEquals(25000L, parseTypedAmountToPaise("250"))
        assertEquals(25050L, parseTypedAmountToPaise("250.5"))
        assertEquals(25050L, parseTypedAmountToPaise("250.50"))
        assertEquals(50L, parseTypedAmountToPaise(".5"))
        assertEquals(50L, parseTypedAmountToPaise(".50"))
        assertEquals(5L, parseTypedAmountToPaise(".05"))
        assertEquals(100L, parseTypedAmountToPaise("1"))
        assertEquals(123456700L, parseTypedAmountToPaise("1234567")) // 7 digits
    }

    @Test
    fun parseTypedAmountToPaise_invalidExamples() {
        assertNull(parseTypedAmountToPaise("0"))
        assertNull(parseTypedAmountToPaise("0.00"))
        assertNull(parseTypedAmountToPaise(""))
        assertNull(parseTypedAmountToPaise("   "))
        assertNull(parseTypedAmountToPaise("250.555")) // 3 decimal places
        assertNull(parseTypedAmountToPaise("12345678")) // 8 digits before point
        assertNull(parseTypedAmountToPaise("-250"))
        assertNull(parseTypedAmountToPaise("."))
        assertNull(parseTypedAmountToPaise("abc"))
    }

    // ─── Polish Item 7: Round-Trip with parseUpiQr ───

    @Test
    fun roundTrip_buildPayloadWithAmount_matchesExpectedAmountInParseUpiQr() {
        val cases = listOf(
            "alice@okaxis" to 25050L,       // decimal ₹250.50
            "merchant@upi" to 25000L,       // whole ₹250.00
            "9876543210@ybl" to 12_500_050L // large ₹1,25,000.50 (no payment cap on My QR)
        )
        for ((originalId, originalPaise) in cases) {
            val payload = buildUpiQrPayload(originalId, originalPaise)
            org.junit.Assert.assertNotNull(payload)

            val parsed = parseUpiQr(payload!!)
            org.junit.Assert.assertNotNull(parsed)
            assertEquals(originalId, parsed?.upiId)
            assertEquals(originalPaise, parsed?.expectedAmountPaise)
        }
    }
}
