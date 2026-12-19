package com.mcpay.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistorySearchMatcherTest {

    @Test
    fun emptyOrWhitespaceQuery_matchesEverything() {
        assertTrue(matchesSearch("", "Ramesh", "9876543210", "9876543210", "ramesh@upi", 25000L))
        assertTrue(matchesSearch("   ", "Ramesh", "9876543210", "9876543210", "ramesh@upi", 25000L))
        assertTrue(matchesSearch("", null, null, null, null, null))
    }

    @Test
    fun displayNameMatch_caseInsensitiveSubstring() {
        assertTrue(matchesSearch("ram", "Ramesh Kumar", "9876543210", "9876543210", "ramesh@upi", 25000L))
        assertTrue(matchesSearch("KUMAR", "Ramesh Kumar", "9876543210", "9876543210", "ramesh@upi", 25000L))
        assertFalse(matchesSearch("Suresh", "Ramesh Kumar", "9876543210", "9876543210", "ramesh@upi", 25000L))
    }

    @Test
    fun upiIdMatch_caseInsensitiveSubstring() {
        assertTrue(matchesSearch("baroda", "Alice", "alice@barodampay", null, "alice@barodampay", 10000L))
        assertTrue(matchesSearch("ALICE@", "Alice", "alice@barodampay", null, "alice@barodampay", 10000L))
        assertFalse(matchesSearch("icici", "Alice", "alice@barodampay", null, "alice@barodampay", 10000L))
    }

    @Test
    fun phoneMatch_ignoresSpacesDashesLeadingPlus91AndZero() {
        // Space-separated query matching clean 10-digit phone
        assertTrue(matchesSearch("98765 43210", "Unknown", "9876543210", "9876543210", null, null))

        // +91 query matching clean 10-digit phone
        assertTrue(matchesSearch("+91 9876543210", "Unknown", "9876543210", "9876543210", null, null))

        // Query matching phone stored with 0 prefix
        assertTrue(matchesSearch("9876543210", "Unknown", "09876543210", "09876543210", null, null))

        // Query matching phone stored with +91 and dashes
        assertTrue(matchesSearch("9876543210", "Unknown", "+91-98765-43210", "+91-98765-43210", null, null))
    }

    @Test
    fun phoneMatch_partialMatches3OrMoreDigitsAnywhere() {
        // 3 digits
        assertTrue(matchesSearch("432", "Unknown", "9876543210", "9876543210", null, null))
        assertTrue(matchesSearch("210", "Unknown", "9876543210", "9876543210", null, null))

        // 4 digits
        assertTrue(matchesSearch("6543", "Unknown", "9876543210", "9876543210", null, null))

        // 2 digits does NOT match phone number substring
        assertFalse(matchesSearch("43", "Unknown", "9876543210", "9876543210", null, null))
    }

    @Test
    fun amountMatch_wholeRupeesMatchesExactRupeesAndRupeesWithPaise() {
        // "250" query matches payments of ₹250 (25000 paise) and ₹250.50 (25050 paise)
        assertTrue(matchesSearch("250", "Unknown", "9876543210", null, null, 25000L))
        assertTrue(matchesSearch("250", "Unknown", "9876543210", null, null, 25050L))
        assertTrue(matchesSearch("₹250", "Unknown", "9876543210", null, null, 25000L))

        // Does NOT match ₹2500 (250000 paise)
        assertFalse(matchesSearch("250", "Unknown", "9876543210", null, null, 250000L))
        // Does NOT match ₹25 (2500 paise)
        assertFalse(matchesSearch("250", "Unknown", "9876543210", null, null, 2500L))
    }

    @Test
    fun amountMatch_decimalMatchesExactPaise() {
        // "250.50" matches exactly 25050 paise
        assertTrue(matchesSearch("250.50", "Unknown", "9876543210", null, null, 25050L))
        assertTrue(matchesSearch("₹250.50", "Unknown", "9876543210", null, null, 25050L))

        // "250.5" also parses to 25050 paise
        assertTrue(matchesSearch("250.5", "Unknown", "9876543210", null, null, 25050L))

        // "250.50" does NOT match 25000 paise (₹250.00)
        assertFalse(matchesSearch("250.50", "Unknown", "9876543210", null, null, 25000L))
    }

    @Test
    fun amountMatch_unknownAmountNeverMatchesAmountQuery() {
        assertFalse(matchesSearch("250", "Unknown", "9876543210", null, null, null))
        assertFalse(matchesSearch("250.50", "Unknown", "9876543210", null, null, null))
        assertFalse(matchesSearch("₹100", "Unknown", "9876543210", null, null, null))
    }

    @Test
    fun completelyUnrelatedQuery_returnsFalse() {
        assertFalse(matchesSearch("zebra", "Ramesh", "9876543210", "9876543210", "ramesh@upi", 25000L))
    }
}
