package com.mcpay.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PayFunnelReducersTest {

    // ── Number Entry Reducer Tests ────────────────────────────────────

    @Test
    fun onNumberDigit_appendsDigitsUpToTen() {
        var num = ""
        "9876543210".forEach { ch ->
            num = PayFunnelReducers.onNumberDigit(num, ch)
        }
        assertEquals("9876543210", num)

        // 11th digit is ignored
        val afterExtra = PayFunnelReducers.onNumberDigit(num, '9')
        assertEquals("9876543210", afterExtra)
    }

    @Test
    fun onNumberDigit_ignoresNonDigits() {
        var num = "98"
        num = PayFunnelReducers.onNumberDigit(num, 'a')
        num = PayFunnelReducers.onNumberDigit(num, '.')
        num = PayFunnelReducers.onNumberDigit(num, '-')
        assertEquals("98", num)
    }

    @Test
    fun onNumberBackspace_removesLastDigitAndHandlesEmpty() {
        var num = "987"
        num = PayFunnelReducers.onNumberBackspace(num)
        assertEquals("98", num)

        num = PayFunnelReducers.onNumberBackspace(num)
        assertEquals("9", num)

        num = PayFunnelReducers.onNumberBackspace(num)
        assertEquals("", num)

        num = PayFunnelReducers.onNumberBackspace(num)
        assertEquals("", num)
    }

    // ── Number Display Grouping Tests (5+5) ───────────────────────────

    @Test
    fun groupPhoneNumberDigits_partialAndFullInput() {
        assertEquals("", PayFunnelReducers.groupPhoneNumberDigits(""))
        assertEquals("9", PayFunnelReducers.groupPhoneNumberDigits("9"))
        assertEquals("98765", PayFunnelReducers.groupPhoneNumberDigits("98765"))
        assertEquals("98765 4", PayFunnelReducers.groupPhoneNumberDigits("987654"))
        assertEquals("98765 43210", PayFunnelReducers.groupPhoneNumberDigits("9876543210"))
        // Ignores characters past 10
        assertEquals("98765 43210", PayFunnelReducers.groupPhoneNumberDigits("9876543210999"))
    }

    @Test
    fun formatNumberDisplay_returnsAccurateTypedAndPlaceholder() {
        // Empty
        val empty = PayFunnelReducers.formatNumberDisplay("")
        assertEquals("", empty.typedFormatted)
        assertEquals("00000 00000", empty.placeholderFormatted)

        // 2 digits
        val two = PayFunnelReducers.formatNumberDisplay("98")
        assertEquals("98", two.typedFormatted)
        assertEquals("000 00000", two.placeholderFormatted)

        // 5 digits
        val five = PayFunnelReducers.formatNumberDisplay("98765")
        assertEquals("98765", five.typedFormatted)
        assertEquals(" 00000", five.placeholderFormatted)

        // 6 digits
        val six = PayFunnelReducers.formatNumberDisplay("987654")
        assertEquals("98765 4", six.typedFormatted)
        assertEquals("0000", six.placeholderFormatted)

        // 10 digits (complete)
        val full = PayFunnelReducers.formatNumberDisplay("9876543210")
        assertEquals("98765 43210", full.typedFormatted)
        assertEquals("", full.placeholderFormatted)
    }

    // ── Amount Entry Reducer Tests ────────────────────────────────────

    @Test
    fun onAmountDigit_allowsUpToCap10000_andIgnoresDigitAboveCap() {
        var amt = ""
        "10000".forEach { ch ->
            amt = PayFunnelReducers.onAmountDigit(amt, ch)
        }
        assertEquals("10000", amt)

        // Any further digit is ignored
        assertEquals("10000", PayFunnelReducers.onAmountDigit(amt, '0'))
        assertEquals("10000", PayFunnelReducers.onAmountDigit(amt, '1'))
    }

    @Test
    fun onAmountDigit_typingFiveNinesStopsAt9999() {
        var amt = ""
        "99999".forEach { ch ->
            amt = PayFunnelReducers.onAmountDigit(amt, ch)
        }
        assertEquals("9999", amt)
    }

    @Test
    fun onAmountDigit_preventsLeadingZeros() {
        // Typing 0 when empty gives "0"
        val zero = PayFunnelReducers.onAmountDigit("", '0')
        assertEquals("0", zero)

        // Typing another 0 on "0" stays "0"
        val doubleZero = PayFunnelReducers.onAmountDigit("0", '0')
        assertEquals("0", doubleZero)

        // Typing 5 on "0" replaces "0" with "5"
        val replaced = PayFunnelReducers.onAmountDigit("0", '5')
        assertEquals("5", replaced)
    }

    @Test
    fun onAmountDigit_ignoresNonDigits() {
        val amt = "25"
        assertEquals("25", PayFunnelReducers.onAmountDigit(amt, '.'))
        assertEquals("25", PayFunnelReducers.onAmountDigit(amt, 'a'))
        assertEquals("25", PayFunnelReducers.onAmountDigit(amt, '-'))
    }

    @Test
    fun onAmountBackspace_dropsLastDigit() {
        var amt = "250"
        amt = PayFunnelReducers.onAmountBackspace(amt)
        assertEquals("25", amt)

        amt = PayFunnelReducers.onAmountBackspace(amt)
        assertEquals("2", amt)

        amt = PayFunnelReducers.onAmountBackspace(amt)
        assertEquals("", amt)

        amt = PayFunnelReducers.onAmountBackspace(amt)
        assertEquals("", amt)
    }

    @Test
    fun onAmountDigitChecked_reportsCapHitOnlyWhenRefused() {
        // Typing within the cap gives capHit = false
        assertEquals(AmountDigitResult("9999", capHit = false), PayFunnelReducers.onAmountDigitChecked("999", '9'))
        assertEquals(AmountDigitResult("10000", capHit = false), PayFunnelReducers.onAmountDigitChecked("1000", '0'))

        // Typing a digit that would push above 10,000 gives capHit = true and preserves value
        assertEquals(AmountDigitResult("9999", capHit = true), PayFunnelReducers.onAmountDigitChecked("9999", '9'))
        assertEquals(AmountDigitResult("10000", capHit = true), PayFunnelReducers.onAmountDigitChecked("10000", '0'))

        // Leading-zero and non-digit cases do not hit cap
        assertEquals(AmountDigitResult("0", capHit = false), PayFunnelReducers.onAmountDigitChecked("", '0'))
        assertEquals(AmountDigitResult("0", capHit = false), PayFunnelReducers.onAmountDigitChecked("0", '0'))
        assertEquals(AmountDigitResult("5", capHit = false), PayFunnelReducers.onAmountDigitChecked("0", '5'))
        assertEquals(AmountDigitResult("250", capHit = false), PayFunnelReducers.onAmountDigitChecked("250", '.'))

        // Backspace drops cleanly and does not fail on empty
        assertEquals("999", PayFunnelReducers.onAmountBackspace("9999"))
        assertEquals("", PayFunnelReducers.onAmountBackspace(""))
    }
}
