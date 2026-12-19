package com.mcpay.util

object AmountUtils {

    /**
     * Formats an amount in paise to an Indian Rupee string without using floating point.
     * Rule: Whole rupees without decimals (₹240), and ₹240.50 only when paise is non-zero.
     *
     * Examples:
     *   24000L -> "₹240"
     *   24050L -> "₹240.50"
     *   100L -> "₹1"
     *   105L -> "₹1.05"
     */
    fun formatRupees(amountPaise: Long): String {
        val rupees = amountPaise / 100L
        val paise = amountPaise % 100L
        return if (paise == 0L) {
            "₹$rupees"
        } else {
            "₹$rupees.${paise.toString().padStart(2, '0')}"
        }
    }

    /**
     * Formats an amount in paise or returns "Amount unknown" if null (Phase 3 Spec Section 6).
     * Rule: Never returns "₹0" for null amounts.
     */
    fun formatRupeesOrUnknown(amountPaise: Long?): String {
        return if (amountPaise == null) {
            "Amount unknown"
        } else {
            formatRupees(amountPaise)
        }
    }
}
