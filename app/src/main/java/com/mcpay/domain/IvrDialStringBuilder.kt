package com.mcpay.domain

/**
 * Result of building an IVR dial string.
 * Either Success containing the full dial string, or Error containing a descriptive reason.
 */
sealed class IvrDialResult {
    data class Success(val dialString: String) : IvrDialResult()
    data class Error(val reason: String) : IvrDialResult()
}

/**
 * Pure Kotlin IVR Dial String Builder with no Android dependencies.
 *
 * Dial string format:
 *   tel:08045163666,,1,<10-digit-number>,,<amount>,,1
 *
 * Example:
 *   tel:08045163666,,1,9999999999,,250,,1
 */
object IvrDialStringBuilder {

    // ── IVR Telephony Constants ──────────────────────────────────────────
    const val IVR_NUMBER: String = "08045163666"
    const val MENU_TRANSFER_KEY: String = "1"
    const val CONFIRM_TRANSFER_KEY: String = "1"

    // ── Tunable Pause Constants (',' represents ~2s pause in the dialer) ──
    const val PAUSE_AFTER_DIAL: String = ",,"
    const val PAUSE_AFTER_MENU: String = ","
    const val PAUSE_AFTER_NUMBER: String = ",,"
    const val PAUSE_AFTER_AMOUNT: String = ",,"

    /**
     * Cleans and validates an Indian mobile number.
     * Strips whitespace, dashes, brackets.
     * Removes leading "+91" or "91" (if 12 digits) or leading "0" (if 11 digits).
     * Must result in exactly 10 digits starting with 6, 7, 8, or 9.
     */
    fun cleanAndValidateNumber(rawNumber: String): Result<String> {
        val trimmed = rawNumber.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Mobile number cannot be empty."))
        }

        // Strip spaces, dashes, brackets
        var cleaned = trimmed.replace(Regex("[\\s\\-\\(\\)]"), "")

        // Remove leading '+' if present
        if (cleaned.startsWith("+")) {
            cleaned = cleaned.substring(1)
        }

        // If 12 digits and starts with "91", strip "91"
        if (cleaned.length == 12 && cleaned.startsWith("91")) {
            cleaned = cleaned.substring(2)
        }
        // If 11 digits and starts with "0", strip "0"
        else if (cleaned.length == 11 && cleaned.startsWith("0")) {
            cleaned = cleaned.substring(1)
        }

        // Must consist only of digits
        if (!cleaned.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("Mobile number contains non-digit characters."))
        }

        // Must be exactly 10 digits
        if (cleaned.length != 10) {
            return Result.failure(IllegalArgumentException("Mobile number must be exactly 10 digits (got ${cleaned.length} digits)."))
        }

        // Must start with 6, 7, 8, or 9 in India
        val firstChar = cleaned.first()
        if (firstChar !in listOf('6', '7', '8', '9')) {
            return Result.failure(IllegalArgumentException("Mobile number must start with 6, 7, 8, or 9 (got $firstChar)."))
        }

        return Result.success(cleaned)
    }

    /**
     * Cleans and validates an amount in whole rupees (integer).
     * Rejects non-digits, decimals, amounts <= 0, and strips leading zeros.
     * Money is strictly kept as an integer (Long); never floating point.
     */
    fun cleanAndValidateAmount(rawAmount: String): Result<Long> {
        val trimmed = rawAmount.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Amount cannot be empty."))
        }

        // Reject decimals explicitly
        if (trimmed.contains(".")) {
            return Result.failure(IllegalArgumentException("Amount must be in whole rupees with no decimals."))
        }

        // Must be digits only
        if (!trimmed.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("Amount must contain only digits."))
        }

        // Strip leading zeros
        val stripped = trimmed.trimStart('0')
        if (stripped.isEmpty()) {
            return Result.failure(IllegalArgumentException("Amount must be greater than 0."))
        }

        val amountRupees = stripped.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Amount is too large to process."))

        when (validatePaymentAmount(amountRupees)) {
            AmountCheck.Zero -> return Result.failure(IllegalArgumentException("Amount must be greater than 0."))
            AmountCheck.TooLarge -> return Result.failure(
                IllegalArgumentException("Amount cannot exceed ₹${formatIndianNumber(MAX_PAYMENT_RUPEES)}.")
            )
            AmountCheck.Valid -> Unit
        }

        return Result.success(amountRupees)
    }

    /**
     * Builds the complete IVR dial string.
     */
    fun buildIvrDialString(rawNumber: String, rawAmount: String): IvrDialResult {
        val numberResult = cleanAndValidateNumber(rawNumber)
        if (numberResult.isFailure) {
            return IvrDialResult.Error(numberResult.exceptionOrNull()?.message ?: "Invalid mobile number.")
        }

        val amountResult = cleanAndValidateAmount(rawAmount)
        if (amountResult.isFailure) {
            return IvrDialResult.Error(amountResult.exceptionOrNull()?.message ?: "Invalid amount.")
        }

        val validNumber = numberResult.getOrThrow()
        val validAmount = amountResult.getOrThrow()

        val dialString = "tel:$IVR_NUMBER$PAUSE_AFTER_DIAL$MENU_TRANSFER_KEY$PAUSE_AFTER_MENU$validNumber$PAUSE_AFTER_NUMBER$validAmount$PAUSE_AFTER_AMOUNT$CONFIRM_TRANSFER_KEY"

        return IvrDialResult.Success(dialString)
    }
}
