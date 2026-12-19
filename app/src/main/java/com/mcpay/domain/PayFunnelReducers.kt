package com.mcpay.domain

/**
 * Visual formatting data for the grouped 5+5 phone number display.
 */
data class NumberDisplayData(
    val typedFormatted: String,
    val placeholderFormatted: String,
)

/**
 * Result of applying a single digit keypress to the payment amount reducer.
 */
data class AmountDigitResult(
    val value: String,
    val capHit: Boolean,
)

/**
 * Pure reducers and formatters for the payment funnel (UI_REDESIGN_SPEC.md §5.3 & §5.4).
 */
object PayFunnelReducers {

    const val MAX_PHONE_DIGITS = 10

    /**
     * Appends a digit to the phone number input up to 10 digits. Extra digits are ignored.
     * Only accepts '0'..'9'.
     */
    fun onNumberDigit(current: String, digit: Char): String {
        if (!digit.isDigit()) return current
        if (current.length >= MAX_PHONE_DIGITS) return current
        return current + digit
    }

    /**
     * Removes the last digit from the phone number input.
     */
    fun onNumberBackspace(current: String): String {
        return if (current.isNotEmpty()) current.dropLast(1) else ""
    }

    /**
     * Formats phone digits into 5+5 grouped presentation with space.
     * E.g. "98765" -> "98765", "987654" -> "98765 4", "9876543210" -> "98765 43210".
     */
    fun groupPhoneNumberDigits(digits: String): String {
        val clean = digits.filter { it.isDigit() }.take(MAX_PHONE_DIGITS)
        return if (clean.length <= 5) {
            clean
        } else {
            "${clean.substring(0, 5)} ${clean.substring(5)}"
        }
    }

    /**
     * Produces typed portion and matching placeholder portion so the UI can render
     * the exact 5+5 display with a dim placeholder for remaining digits (e.g. "00000 00000").
     */
    fun formatNumberDisplay(digits: String): NumberDisplayData {
        val clean = digits.filter { it.isDigit() }.take(MAX_PHONE_DIGITS)
        val typedFormatted = groupPhoneNumberDigits(clean)

        val totalDigits = clean.length
        val remaining = MAX_PHONE_DIGITS - totalDigits
        if (remaining <= 0) {
            return NumberDisplayData(typedFormatted, "")
        }

        val placeholderRaw = "0".repeat(remaining)
        val placeholderFormatted = if (totalDigits < 5) {
            val firstPartRemain = 5 - totalDigits
            val p1 = "0".repeat(firstPartRemain)
            val p2 = "0".repeat(5)
            "$p1 $p2"
        } else {
            // Already 5 or more digits typed; space already inserted in typed text if totalDigits > 5
            if (totalDigits == 5) {
                // Typed has "XXXXX", placeholder needs leading space: " 00000"
                " $placeholderRaw"
            } else {
                placeholderRaw
            }
        }

        return NumberDisplayData(typedFormatted, placeholderFormatted)
    }

    /**
     * Appends a digit to the amount input and reports whether [MAX_PAYMENT_RUPEES] was hit.
     * Rules:
     * - Only digits '0'..'9' accepted.
     * - No decimal point.
     * - Ignores any digit that would push the amount above [MAX_PAYMENT_RUPEES], returning capHit = true.
     * - No leading zeros: typing '0' when empty or "0" stays "0"; typing 1..9 replaces a lone "0".
     */
    fun onAmountDigitChecked(current: String, digit: Char): AmountDigitResult {
        if (!digit.isDigit()) return AmountDigitResult(current, capHit = false)

        val candidate = if (current.isEmpty() || current == "0") {
            if (digit == '0') return AmountDigitResult("0", capHit = false) else digit.toString()
        } else {
            current + digit
        }

        val parsed = candidate.toLongOrNull() ?: return AmountDigitResult(current, capHit = true)
        if (parsed > MAX_PAYMENT_RUPEES) {
            return AmountDigitResult(current, capHit = true)
        }

        return AmountDigitResult(candidate, capHit = false)
    }

    /**
     * Appends a digit to the amount input.
     * Delegates to [onAmountDigitChecked] and returns the updated string.
     */
    fun onAmountDigit(current: String, digit: Char): String {
        return onAmountDigitChecked(current, digit).value
    }

    /**
     * Removes the last digit from the amount input.
     */
    fun onAmountBackspace(current: String): String {
        if (current.isEmpty()) return ""
        val dropped = current.dropLast(1)
        return dropped
    }
}
