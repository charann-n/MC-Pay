package com.mcpay.domain

import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Parsed representation of a UPI QR Code (Phase 3 Spec Section 4).
 */
data class UpiQr(
    val upiId: String,
    val name: String?,
    val expectedAmountPaise: Long?,
    val looksLikeMerchant: Boolean,
)

/**
 * Pure Kotlin parser for UPI QR payload strings (Phase 3 Spec Section 4).
 * Has zero Android dependencies.
 */
object UpiQrParser {

    private const val UPI_SCHEME_PREFIX = "upi://pay?"

    /**
     * Parses a raw scanned QR text into a [UpiQr], or returns null if not a valid UPI QR.
     */
    fun parseUpiQr(text: String): UpiQr? {
        val trimmed = text.trim()
        if (!trimmed.startsWith(UPI_SCHEME_PREFIX, ignoreCase = true)) {
            return null
        }

        val queryString = trimmed.substring(UPI_SCHEME_PREFIX.length).trim()
        if (queryString.isEmpty()) {
            return null
        }

        val params = mutableMapOf<String, String>()
        val pairs = queryString.split('&')
        for (pair in pairs) {
            if (pair.isEmpty()) continue
            val eqIdx = pair.indexOf('=')
            val rawKey = if (eqIdx != -1) pair.substring(0, eqIdx) else pair
            val rawVal = if (eqIdx != -1) pair.substring(eqIdx + 1) else ""
            val key = decodeUrl(rawKey).lowercase().trim()
            val value = decodeUrl(rawVal).trim()
            if (key.isNotEmpty()) {
                params[key] = value
            }
        }

        // 1. pa (UPI ID) - Required
        val rawPa = params["pa"] ?: return null
        val validatedUpiId = validateAndNormalizeUpiId(rawPa) ?: return null

        // 2. pn (Payee Name) - Optional, max 60 chars
        val rawPn = params["pn"]
        val name = if (!rawPn.isNullOrBlank()) {
            rawPn.take(60)
        } else {
            null
        }

        // 3. am (Amount) - Optional, parsed to exact paise without floats
        val rawAm = params["am"]
        val expectedAmountPaise = if (!rawAm.isNullOrBlank()) {
            parseAmountToPaise(rawAm)
        } else {
            null
        }

        // 4. Merchant markers: tr, tid, mc
        val hasTr = !params["tr"].isNullOrBlank()
        val hasTid = !params["tid"].isNullOrBlank()
        val hasMc = !params["mc"].isNullOrBlank()
        val looksLikeMerchant = hasTr || hasTid || hasMc

        return UpiQr(
            upiId = validatedUpiId,
            name = name,
            expectedAmountPaise = expectedAmountPaise,
            looksLikeMerchant = looksLikeMerchant,
        )
    }

    /**
     * Strict UPI ID validation (Phase 3 Spec Section 4):
     * - Must contain exactly one '@'.
     * - Allowed characters: letters, digits, '.', '-', '_'.
     * - Never '*', '#', or spaces.
     * - Lowercase normalized.
     */
    fun validateAndNormalizeUpiId(raw: String): String? {
        val trimmed = raw.trim()
        val atIndex = trimmed.indexOf('@')
        if (atIndex <= 0 || atIndex != trimmed.lastIndexOf('@') || atIndex == trimmed.length - 1) {
            return null
        }

        val user = trimmed.substring(0, atIndex)
        val handle = trimmed.substring(atIndex + 1)

        val isValidPart: (String) -> Boolean = { part ->
            part.isNotEmpty() && part.all { c ->
                (c in 'a'..'z') || (c in 'A'..'Z') || (c in '0'..'9') || c == '.' || c == '-' || c == '_'
            }
        }

        if (!isValidPart(user) || !isValidPart(handle)) {
            return null
        }

        return trimmed.lowercase()
    }

    /**
     * Parses currency string (e.g. "250.50", "250", "0.5") into exact paise (Long) without floating point.
     */
    fun parseAmountToPaise(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val regex = Regex("^([0-9]+)(?:\\.([0-9]{1,2}))?$")
        val match = regex.matchEntire(trimmed) ?: return null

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

    private fun decodeUrl(value: String): String {
        return try {
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
        } catch (_: Exception) {
            value
        }
    }
}

/**
 * Top-level convenience pure function matching Phase 3 spec.
 */
fun parseUpiQr(text: String): UpiQr? = UpiQrParser.parseUpiQr(text)
