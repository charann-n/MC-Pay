package com.mcpay.domain

/**
 * Pure domain logic for My QR (UI_REDESIGN_SPEC.md §5.7).
 * Note: My QR amounts represent money coming IN and are NOT subject to the ₹10,000 outgoing payment cap.
 * Whole part up to 7 digits, up to 2 decimal digits.
 */
object MyQrAmountLogic {

    const val MAX_MY_QR_WHOLE_DIGITS = 7
    const val MAX_MY_QR_DECIMAL_DIGITS = 2

    /**
     * Pure decimal amount entry reducer for the My QR keypad (with '.' and backspace).
     * Rules:
     * - Digits '0'..'9' append:
     *   - Whole part at most 7 digits.
     *   - After '.', at most 2 decimal digits.
     *   - No leading zeros before decimal ("0" then '5' -> "5", "0" then '0' -> "0").
     * - '.' allowed at most once; '.' when empty becomes "0.".
     * - '<' or '\b' (backspace) removes one character, safely returning "" when empty.
     * - Any other key is ignored.
     */
    fun onDecimalAmountKey(current: String, key: Char): String {
        return when (key) {
            in '0'..'9' -> {
                if (current.contains('.')) {
                    val decPart = current.substringAfter('.')
                    if (decPart.length >= MAX_MY_QR_DECIMAL_DIGITS) {
                        current
                    } else {
                        current + key
                    }
                } else {
                    when (current) {
                        "" -> key.toString()
                        "0" -> if (key == '0') "0" else key.toString()
                        else -> {
                            if (current.length >= MAX_MY_QR_WHOLE_DIGITS) current else current + key
                        }
                    }
                }
            }
            '.' -> {
                when {
                    current.contains('.') -> current
                    current.isEmpty() -> "0."
                    else -> "$current."
                }
            }
            '<', '\b' -> {
                if (current.isEmpty()) "" else current.dropLast(1)
            }
            else -> current
        }
    }

    /**
     * Detects whether [upiId] starts with a 10-digit mobile number (e.g. "9876543210@ybl")
     * and returns it formatted as "+91 98765 43210", or null otherwise.
     */
    fun extractFormattedPhoneFromUpiId(upiId: String): String? {
        val trimmed = upiId.trim()
        if (!trimmed.contains('@')) return null
        val userPart = trimmed.substringBefore('@')
        if (userPart.length != 10 || !userPart.all { it.isDigit() }) {
            return null
        }
        return "+91 ${userPart.substring(0, 5)} ${userPart.substring(5)}"
    }
}

/**
 * Top-level convenience pure function matching U5.2 naming.
 */
fun onDecimalAmountKey(current: String, key: Char): String =
    MyQrAmountLogic.onDecimalAmountKey(current, key)
