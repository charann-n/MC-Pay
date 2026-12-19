package com.mcpay.domain

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Pure Kotlin functions for building and parsing UPI QR Payload (Step 9 & Polish Item 7).
 * Format: "upi://pay?pa=<upiId>&cu=INR[&am=<amount>]" with URL-encoded UPI ID.
 */
object UpiQrBuilder {

    /**
     * Builds the standard UPI deep-link URL for QR codes.
     * With an amount (> 0 paise), returns "upi://pay?pa=<url-encoded id>&cu=INR&am=<amount>",
     * formatted with INTEGER maths only (no floats) using exactly two decimal places (e.g. 25000 -> "250.00").
     * Without an amount or if amountPaise <= 0, returns the plain "upi://pay?pa=<url-encoded id>&cu=INR".
     * Returns null if the UPI ID is blank or invalid.
     */
    fun buildUpiQrPayload(upiId: String, amountPaise: Long? = null): String? {
        val trimmed = upiId.trim()
        if (trimmed.isEmpty() || !trimmed.contains("@") || trimmed.startsWith("@") || trimmed.endsWith("@")) {
            return null
        }
        val parts = trimmed.split('@')
        if (parts.size != 2 || parts[0].isEmpty() || parts[1].isEmpty()) {
            return null
        }

        val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name()).replace("+", "%20")
        val base = "upi://pay?pa=$encoded&cu=INR"

        if (amountPaise == null || amountPaise <= 0L) {
            return base
        }

        val rupees = amountPaise / 100L
        val paise = amountPaise % 100L
        val formattedAmount = "$rupees.${paise.toString().padStart(2, '0')}"
        return "$base&am=$formattedAmount"
    }

    /**
     * Pure function to parse a typed currency string (e.g. "250", "250.5", "250.50", ".5")
     * into exact paise (Long) without floating-point math.
     * Enforces at most 7 digits before the decimal point, and at most 2 decimal places.
     * Returns null for zero, negative, empty, > 7 whole digits, > 2 decimal places, or invalid input.
     */
    fun parseTypedAmountToPaise(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val normalized = if (trimmed.startsWith(".")) "0$trimmed" else trimmed
        val regex = Regex("^([0-9]{1,7})(?:\\.([0-9]{1,2}))?$")
        val match = regex.matchEntire(normalized) ?: return null

        val rupees = match.groupValues[1].toLongOrNull() ?: return null
        val decimalPart = match.groupValues[2]

        val paise = when (decimalPart.length) {
            0 -> 0L
            1 -> (decimalPart + "0").toLong()
            2 -> decimalPart.toLong()
            else -> return null
        }

        val total = rupees * 100L + paise
        return if (total > 0L) total else null
    }
}

/**
 * Top-level convenience pure function matching Polish Item 7 spec.
 */
fun buildUpiQrPayload(upiId: String, amountPaise: Long? = null): String? =
    UpiQrBuilder.buildUpiQrPayload(upiId, amountPaise)

fun parseTypedAmountToPaise(raw: String): Long? =
    UpiQrBuilder.parseTypedAmountToPaise(raw)
