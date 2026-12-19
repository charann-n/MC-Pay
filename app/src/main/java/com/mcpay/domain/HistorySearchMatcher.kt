package com.mcpay.domain

/**
 * Pure search matching logic for History / Recents screen (Polish Item 8).
 * Has zero Android dependencies.
 */
object HistorySearchMatcher {

    /**
     * Determines whether a payment or person matches the user's search query.
     * Rules:
     * - Case-insensitive; trimmed query.
     * - Empty query matches everything.
     * - Matches any part of display name, UPI ID, or payee key.
     * - Phone matching ignores spaces, dashes, leading +91 or 0; partial query of 3+ digits matches anywhere.
     * - Amount matching: whole rupees query ("250") matches payments starting with that rupee amount (₹250 and ₹250.50);
     *   exact decimal query ("250.50") matches exact paise; unknown amounts never match an amount query.
     */
    fun matchesSearch(
        query: String,
        displayName: String?,
        payeeKey: String?,
        payeePhone: String?,
        payeeUpiId: String?,
        amountPaise: Long?,
    ): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true

        val lowerQuery = trimmed.lowercase()

        // 1. Display name match (case-insensitive substring when not a raw phone number)
        if (displayName != null && !isPossiblePhone(displayName) && displayName.lowercase().contains(lowerQuery)) {
            return true
        }

        // 2. UPI ID match (case-insensitive substring)
        if (payeeUpiId != null && payeeUpiId.lowercase().contains(lowerQuery)) {
            return true
        }

        // 3. Payee key match (if key is a custom non-phone identifier or handle)
        if (payeeKey != null && !isPossiblePhone(payeeKey) && payeeKey.lowercase().contains(lowerQuery)) {
            return true
        }

        // 4. Phone number match
        val queryDigits = extractPhoneDigits(trimmed)
        if (queryDigits.length >= 3) {
            val candidatePhones = listOfNotNull(
                payeePhone,
                payeeKey?.takeIf { isPossiblePhone(it) },
                displayName?.takeIf { isPossiblePhone(it) },
            )
            for (candidate in candidatePhones) {
                val candidateDigits = extractPhoneDigits(candidate)
                if (candidateDigits.contains(queryDigits)) {
                    return true
                }
            }
        }

        // 5. Amount match
        if (amountPaise != null) {
            val amountQueryStr = trimmed.removePrefix("₹").trim()
            if (amountQueryStr.isNotEmpty()) {
                if (amountQueryStr.all { it.isDigit() }) {
                    val queryRupees = amountQueryStr.toLongOrNull()
                    if (queryRupees != null) {
                        val paymentRupees = amountPaise / 100L
                        if (paymentRupees == queryRupees) {
                            return true
                        }
                    }
                } else {
                    val parsedPaise = parseTypedAmountToPaise(amountQueryStr)
                    if (parsedPaise != null && parsedPaise == amountPaise) {
                        return true
                    }
                }
            }
        }

        return false
    }

    /**
     * Normalizes a phone number for comparison by extracting digits and
     * stripping leading "+91", leading "91" (when 12 digits), or leading "0" (when 11 digits).
     */
    fun extractPhoneDigits(raw: String?): String {
        if (raw == null) return ""
        val trimmed = raw.trim()
        val digitsOnly = trimmed.filter { it.isDigit() }
        return when {
            trimmed.startsWith("+91") && digitsOnly.startsWith("91") && digitsOnly.length > 10 -> digitsOnly.drop(2)
            digitsOnly.length == 12 && digitsOnly.startsWith("91") -> digitsOnly.drop(2)
            digitsOnly.length == 11 && digitsOnly.startsWith("0") -> digitsOnly.drop(1)
            else -> digitsOnly
        }
    }

    fun isPossiblePhone(raw: String?): Boolean {
        if (raw == null) return false
        if (raw.contains("@")) return false
        if (raw.any { it.isLetter() }) return false
        val digits = raw.filter { it.isDigit() }
        return digits.length in 7..15
    }
}

/**
 * Top-level convenience pure function for Polish Item 8.
 */
fun matchesSearch(
    query: String,
    displayName: String?,
    payeeKey: String?,
    payeePhone: String?,
    payeeUpiId: String?,
    amountPaise: Long?,
): Boolean = HistorySearchMatcher.matchesSearch(
    query = query,
    displayName = displayName,
    payeeKey = payeeKey,
    payeePhone = payeePhone,
    payeeUpiId = payeeUpiId,
    amountPaise = amountPaise,
)
