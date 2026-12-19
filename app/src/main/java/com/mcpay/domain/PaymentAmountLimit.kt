package com.mcpay.domain

/**
 * 123Pay per-transaction limit; change here to change the cap everywhere.
 */
const val MAX_PAYMENT_RUPEES: Long = 10_000L

/**
 * Result of validating a payment amount in whole rupees.
 */
sealed class AmountCheck {
    data object Valid : AmountCheck()
    data object Zero : AmountCheck()
    data object TooLarge : AmountCheck()
}

/**
 * Pure validator for payment amounts in whole rupees.
 * Rejects amounts <= 0 ([AmountCheck.Zero]) and > [MAX_PAYMENT_RUPEES] ([AmountCheck.TooLarge]).
 */
fun validatePaymentAmount(rupees: Long): AmountCheck {
    return when {
        rupees <= 0L -> AmountCheck.Zero
        rupees > MAX_PAYMENT_RUPEES -> AmountCheck.TooLarge
        else -> AmountCheck.Valid
    }
}

/**
 * Formats a non-negative integer using Indian digit grouping (e.g. 10000 -> "10,000", 100000 -> "1,00,000").
 */
fun formatIndianNumber(value: Long): String {
    if (value < 0L) return "-${formatIndianNumber(-value)}"
    val digits = value.toString()
    if (digits.length <= 3) return digits
    val last3 = digits.takeLast(3)
    val rest = digits.dropLast(3)
    val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
    return "$groupedRest,$last3"
}

/**
 * Returns the cap label built from [MAX_PAYMENT_RUPEES], e.g. "MAX ₹10,000 PER PAYMENT".
 */
fun formatCapLabel(): String {
    return "MAX ₹${formatIndianNumber(MAX_PAYMENT_RUPEES)} PER PAYMENT"
}
