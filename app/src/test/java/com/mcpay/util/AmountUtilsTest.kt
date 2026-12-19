package com.mcpay.util

import org.junit.Assert.assertEquals
import org.junit.Test

class AmountUtilsTest {

    @Test
    fun formatRupees_wholeRupees_noDecimals() {
        assertEquals("₹240", AmountUtils.formatRupees(24000L))
        assertEquals("₹1", AmountUtils.formatRupees(100L))
        assertEquals("₹1000", AmountUtils.formatRupees(100000L))
        assertEquals("₹0", AmountUtils.formatRupees(0L))
    }

    @Test
    fun formatRupees_withNonZeroPaise_showsTwoDecimals() {
        assertEquals("₹240.50", AmountUtils.formatRupees(24050L))
        assertEquals("₹1.05", AmountUtils.formatRupees(105L))
        assertEquals("₹0.28", AmountUtils.formatRupees(28L))
        assertEquals("₹99.99", AmountUtils.formatRupees(9999L))
    }

    @Test
    fun formatRupeesOrUnknown_nullAmount_returnsAmountUnknown() {
        assertEquals("Amount unknown", AmountUtils.formatRupeesOrUnknown(null))
    }

    @Test
    fun formatRupeesOrUnknown_validAmount_formatsCorrectly() {
        assertEquals("₹240", AmountUtils.formatRupeesOrUnknown(24000L))
        assertEquals("₹240.50", AmountUtils.formatRupeesOrUnknown(24050L))
        assertEquals("₹0", AmountUtils.formatRupeesOrUnknown(0L))
    }
}
