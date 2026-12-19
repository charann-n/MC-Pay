package com.mcpay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MyQrAmountLogicTest {

    private fun typeSequence(seq: String): String {
        var current = ""
        seq.forEach { ch ->
            current = onDecimalAmountKey(current, ch)
        }
        return current
    }

    @Test
    fun onDecimalAmountKey_types250Point50_andParsesCorrectly() {
        val typed = typeSequence("250.50")
        assertEquals("250.50", typed)
        assertEquals(25050L, parseTypedAmountToPaise(typed))
    }

    @Test
    fun onDecimalAmountKey_dotFirstBecomesZeroDot_andHalfBecomesZeroDotFive() {
        val onlyDot = onDecimalAmountKey("", '.')
        assertEquals("0.", onlyDot)
        assertNull(parseTypedAmountToPaise(onlyDot))

        val half = onDecimalAmountKey(onlyDot, '5')
        assertEquals("0.5", half)
        assertEquals(50L, parseTypedAmountToPaise(half))
    }

    @Test
    fun onDecimalAmountKey_preventsLeadingZeros() {
        assertEquals("0", onDecimalAmountKey("", '0'))
        assertEquals("0", onDecimalAmountKey("0", '0'))
        assertEquals("5", onDecimalAmountKey("0", '5'))
    }

    @Test
    fun onDecimalAmountKey_ignoresSecondDecimalAndThirdDecimalDigit() {
        val withOneDot = "25.5"
        assertEquals("25.5", onDecimalAmountKey(withOneDot, '.'))

        val twoDecimals = typeSequence("250.50")
        assertEquals("250.50", twoDecimals)

        // Third decimal digit is ignored
        assertEquals("250.50", onDecimalAmountKey(twoDecimals, '9'))
    }

    @Test
    fun onDecimalAmountKey_enforcesSevenWholeDigitsWithout10kCap() {
        // Above payment cap (25,000) is allowed on My QR
        val twentyFiveK = typeSequence("25000")
        assertEquals("25000", twentyFiveK)
        assertEquals(2_500_000L, parseTypedAmountToPaise(twentyFiveK))

        // 7 whole digits allowed
        val seven = typeSequence("1234567")
        assertEquals("1234567", seven)

        // 8th whole digit ignored
        assertEquals("1234567", onDecimalAmountKey(seven, '8'))

        // Decimal after 7 whole digits is still allowed up to 2 decimal places
        assertEquals("1234567.89", typeSequence("1234567.89"))
    }

    @Test
    fun onDecimalAmountKey_backspaceRemovesOneCharAndHandlesEmpty() {
        assertEquals("", onDecimalAmountKey("", '<'))
        assertEquals("", onDecimalAmountKey("", '\b'))
        assertEquals("25.", onDecimalAmountKey("25.0", '<'))
        assertEquals("25", onDecimalAmountKey("25.", '<'))
        assertEquals("0", onDecimalAmountKey("0.", '\b'))
        assertEquals("", onDecimalAmountKey("0", '<'))
    }

    @Test
    fun extractFormattedPhoneFromUpiId_onlyWhen10DigitPrefix() {
        assertEquals("+91 98765 43210", MyQrAmountLogic.extractFormattedPhoneFromUpiId("9876543210@ybl"))
        assertEquals("+91 99999 88888", MyQrAmountLogic.extractFormattedPhoneFromUpiId("  9999988888@okaxis "))
        assertNull(MyQrAmountLogic.extractFormattedPhoneFromUpiId("merchant@icici"))
        assertNull(MyQrAmountLogic.extractFormattedPhoneFromUpiId("987654321@ybl")) // 9 digits
        assertNull(MyQrAmountLogic.extractFormattedPhoneFromUpiId("98765432101@ybl")) // 11 digits
        assertNull(MyQrAmountLogic.extractFormattedPhoneFromUpiId("alice9876543210@ybl"))
    }
}
