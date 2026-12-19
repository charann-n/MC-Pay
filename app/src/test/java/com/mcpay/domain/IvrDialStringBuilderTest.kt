package com.mcpay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IvrDialStringBuilderTest {

    // ── Exact Example Test ──────────────────────────────────────────────────
    @Test
    fun testExactExampleStringProduced() {
        val result = IvrDialStringBuilder.buildIvrDialString("9999999999", "250")
        assertTrue("Expected Success result", result is IvrDialResult.Success)
        val success = result as IvrDialResult.Success
        assertEquals(
            "tel:08045163666,,1,9999999999,,250,,1",
            success.dialString
        )
    }

    // ── Amount Tests (1-digit, 3-digit, 4-digit) ───────────────────────────
    @Test
    fun testOneDigitAmount() {
        val result = IvrDialStringBuilder.buildIvrDialString("9876543210", "1")
        assertTrue("Expected Success for ₹1", result is IvrDialResult.Success)
        val success = result as IvrDialResult.Success
        assertEquals(
            "tel:08045163666,,1,9876543210,,1,,1",
            success.dialString
        )
    }

    @Test
    fun testThreeDigitAmount() {
        val result = IvrDialStringBuilder.buildIvrDialString("9876543210", "500")
        assertTrue("Expected Success for ₹500", result is IvrDialResult.Success)
        val success = result as IvrDialResult.Success
        assertEquals(
            "tel:08045163666,,1,9876543210,,500,,1",
            success.dialString
        )
    }

    @Test
    fun testFourDigitAmount() {
        val result = IvrDialStringBuilder.buildIvrDialString("9876543210", "5000")
        assertTrue("Expected Success for ₹5000", result is IvrDialResult.Success)
        val success = result as IvrDialResult.Success
        assertEquals(
            "tel:08045163666,,1,9876543210,,5000,,1",
            success.dialString
        )
    }

    // ── Phone Number Format Cleaning Tests ─────────────────────────────────
    @Test
    fun testPlus91WithSpacesFormat() {
        val result = IvrDialStringBuilder.buildIvrDialString("+91 98765 43210", "250")
        assertTrue("Expected Success for +91 with spaces", result is IvrDialResult.Success)
        val success = result as IvrDialResult.Success
        assertEquals(
            "tel:08045163666,,1,9876543210,,250,,1",
            success.dialString
        )
    }

    @Test
    fun testLeadingZeroWithSpacesFormat() {
        val result = IvrDialStringBuilder.buildIvrDialString("098765 43210", "250")
        assertTrue("Expected Success for leading 0 with spaces", result is IvrDialResult.Success)
        val success = result as IvrDialResult.Success
        assertEquals(
            "tel:08045163666,,1,9876543210,,250,,1",
            success.dialString
        )
    }

    @Test
    fun testLeading91WithoutPlusFormat() {
        val result = IvrDialStringBuilder.buildIvrDialString("919876543210", "250")
        assertTrue("Expected Success for 91 prefix", result is IvrDialResult.Success)
        val success = result as IvrDialResult.Success
        assertEquals(
            "tel:08045163666,,1,9876543210,,250,,1",
            success.dialString
        )
    }

    @Test
    fun testNumberWithDashesAndBrackets() {
        val result = IvrDialStringBuilder.buildIvrDialString("+91 (98765) - 43210", "100")
        assertTrue("Expected Success for dashes/brackets", result is IvrDialResult.Success)
        val success = result as IvrDialResult.Success
        assertEquals(
            "tel:08045163666,,1,9876543210,,100,,1",
            success.dialString
        )
    }

    // ── Invalid Phone Number Tests ─────────────────────────────────────────
    @Test
    fun testNumberTooShort() {
        val result = IvrDialStringBuilder.buildIvrDialString("987654321", "250")
        assertTrue("Expected Error for short number", result is IvrDialResult.Error)
        val error = result as IvrDialResult.Error
        assertTrue("Error message should mention 10 digits", error.reason.contains("10 digits"))
    }

    @Test
    fun testNumberTooLong() {
        val result = IvrDialStringBuilder.buildIvrDialString("9876543210123", "250")
        assertTrue("Expected Error for long number", result is IvrDialResult.Error)
        val error = result as IvrDialResult.Error
        assertTrue("Error message should mention 10 digits", error.reason.contains("10 digits"))
    }

    @Test
    fun testNumberStartingWith5() {
        val result = IvrDialStringBuilder.buildIvrDialString("5876543210", "250")
        assertTrue("Expected Error for number starting with 5", result is IvrDialResult.Error)
        val error = result as IvrDialResult.Error
        assertTrue("Error message should mention starting digit", error.reason.contains("must start with 6, 7, 8, or 9"))
    }

    @Test
    fun testNumberWithInvalidLetters() {
        val result = IvrDialStringBuilder.buildIvrDialString("98765ABCD0", "250")
        assertTrue("Expected Error for non-digits", result is IvrDialResult.Error)
        val error = result as IvrDialResult.Error
        assertTrue(error.reason.contains("non-digit"))
    }

    // ── Amount Validation Tests ────────────────────────────────────────────
    @Test
    fun testNonNumericAmount() {
        val result = IvrDialStringBuilder.buildIvrDialString("9876543210", "two hundred")
        assertTrue("Expected Error for non-numeric amount", result is IvrDialResult.Error)
        val error = result as IvrDialResult.Error
        assertTrue(error.reason.contains("only digits"))
    }

    @Test
    fun testAmountZero() {
        val result = IvrDialStringBuilder.buildIvrDialString("9876543210", "0")
        assertTrue("Expected Error for zero amount", result is IvrDialResult.Error)
        val error = result as IvrDialResult.Error
        assertTrue(error.reason.contains("greater than 0"))
    }

    @Test
    fun testAmountMultipleZeros() {
        val result = IvrDialStringBuilder.buildIvrDialString("9876543210", "000")
        assertTrue("Expected Error for multiple zeros", result is IvrDialResult.Error)
        val error = result as IvrDialResult.Error
        assertTrue(error.reason.contains("greater than 0"))
    }

    @Test
    fun testAmountWithLeadingZeros() {
        // "007" should be cleaned to 7 (valid whole rupee amount)
        val result = IvrDialStringBuilder.buildIvrDialString("9876543210", "007")
        assertTrue("Expected Success for stripped leading zeros", result is IvrDialResult.Success)
        val success = result as IvrDialResult.Success
        assertEquals(
            "tel:08045163666,,1,9876543210,,7,,1",
            success.dialString
        )
    }

    @Test
    fun testDecimalAmountRejection() {
        val result = IvrDialStringBuilder.buildIvrDialString("9876543210", "12.5")
        assertTrue("Expected Error for decimal amount", result is IvrDialResult.Error)
        val error = result as IvrDialResult.Error
        assertTrue(error.reason.contains("decimals"))
    }

    @Test
    fun testAnotherDecimalAmountRejection() {
        val result = IvrDialStringBuilder.buildIvrDialString("9876543210", "12.00")
        assertTrue("Expected Error for decimal amount even ending in .00", result is IvrDialResult.Error)
        val error = result as IvrDialResult.Error
        assertTrue(error.reason.contains("decimals"))
    }

    // ── Empty Input Tests ──────────────────────────────────────────────────
    @Test
    fun testEmptyNumber() {
        val result = IvrDialStringBuilder.buildIvrDialString("", "250")
        assertTrue("Expected Error for empty number", result is IvrDialResult.Error)
        val error = result as IvrDialResult.Error
        assertTrue(error.reason.contains("cannot be empty"))
    }

    @Test
    fun testWhitespaceOnlyNumber() {
        val result = IvrDialStringBuilder.buildIvrDialString("   ", "250")
        assertTrue("Expected Error for whitespace number", result is IvrDialResult.Error)
        val error = result as IvrDialResult.Error
        assertTrue(error.reason.contains("cannot be empty"))
    }

    @Test
    fun testEmptyAmount() {
        val result = IvrDialStringBuilder.buildIvrDialString("9876543210", "")
        assertTrue("Expected Error for empty amount", result is IvrDialResult.Error)
        val error = result as IvrDialResult.Error
        assertTrue(error.reason.contains("cannot be empty"))
    }

    @Test
    fun testWhitespaceOnlyAmount() {
        val result = IvrDialStringBuilder.buildIvrDialString("9876543210", "   ")
        assertTrue("Expected Error for whitespace amount", result is IvrDialResult.Error)
        val error = result as IvrDialResult.Error
        assertTrue(error.reason.contains("cannot be empty"))
    }

    @Test
    fun testBothEmpty() {
        val result = IvrDialStringBuilder.buildIvrDialString("", "")
        assertTrue("Expected Error when both empty", result is IvrDialResult.Error)
    }
}
