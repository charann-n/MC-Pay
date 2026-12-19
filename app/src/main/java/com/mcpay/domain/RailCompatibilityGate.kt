package com.mcpay.domain

sealed class GateRail {
    object USSD : GateRail()
    data class IVR(val phoneNumber: String) : GateRail()
}

sealed class GateResult {
    data class Allow(val rail: GateRail, val warning: String? = null) : GateResult()
    data class Block(val reason: String) : GateResult()
}

/**
 * Pure Kotlin carrier routing gate (Phase 3 Spec Section 5).
 * Evaluates whether a scanned QR / UPI ID can be routed on the user's declared carrier.
 */
object RailCompatibilityGate {

    /**
     * Checks if the username portion of a UPI ID is a valid 10-digit Indian mobile number.
     * Starts with 6, 7, 8, or 9 (e.g. "9999999999@ybl" -> "9999999999").
     */
    fun extractPhoneNumberFromUpiId(payeeUpiId: String): String? {
        val userPart = payeeUpiId.substringBefore('@').trim()
        val digits = userPart.filter { it.isDigit() }
        return if (digits.length == 10 && digits[0] in '6'..'9' && userPart == digits) {
            digits
        } else {
            null
        }
    }

    /**
     * Carrier gate routing logic:
     * - Airtel: Allow USSD (primary carrier)
     * - Jio: Allow IVR only if the UPI ID starts with a 10-digit number; otherwise Block
     * - Vi, BSNL, MTNL (and legacy OTHER): Allow USSD with a warning ("Not tested on your carrier")
     */
    fun gate(carrier: String, payeeUpiId: String): GateResult {
        val normalizedCarrier = carrier.trim()
        val numberPart = extractPhoneNumberFromUpiId(payeeUpiId)

        return when {
            normalizedCarrier.equals("Airtel", ignoreCase = true) -> {
                GateResult.Allow(rail = GateRail.USSD, warning = null)
            }
            normalizedCarrier.equals("Jio", ignoreCase = true) -> {
                if (numberPart != null) {
                    GateResult.Allow(rail = GateRail.IVR(numberPart), warning = null)
                } else {
                    GateResult.Block(
                        reason = "Jio does not support USSD (*99#). Payments to a non-mobile UPI ID cannot be completed without internet."
                    )
                }
            }
            else -> {
                // Vi, BSNL, MTNL, or unlisted/legacy carrier
                GateResult.Allow(
                    rail = GateRail.USSD,
                    warning = "Not tested on your carrier"
                )
            }
        }
    }
}
