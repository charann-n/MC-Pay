package com.mcpay.domain

/**
 * Status of the *99*3# USSD check balance feature for a carrier.
 */
data class CheckBalanceStatus(
    val enabled: Boolean,
    val reason: String? = null,
    val warning: String? = null
)

/**
 * Pure function determining whether Check Balance (*99*3#) is available for a given carrier.
 * Rules:
 * - Airtel: enabled, no reason, no warning
 * - Vi, BSNL, MTNL (and legacy OTHER): enabled, warning shown before dialing ("MC'pay's USSD hasn't been tested on your carrier...")
 * - Jio: disabled with reason "Jio reportedly doesn't support USSD (*99#)."
 */
fun checkBalanceAvailability(carrier: String): CheckBalanceStatus {
    val normalized = carrier.trim()
    val isAirtel = normalized.equals("Airtel", ignoreCase = true)
    val isJio = normalized.equals("Jio", ignoreCase = true)

    return when {
        isAirtel -> CheckBalanceStatus(
            enabled = true,
            reason = null,
            warning = null
        )
        isJio -> CheckBalanceStatus(
            enabled = false,
            reason = "Jio reportedly doesn't support USSD (*99#).",
            warning = null
        )
        else -> CheckBalanceStatus(
            enabled = true,
            reason = null,
            warning = "MC'pay's USSD hasn't been tested on your carrier. Scan QR may not work. Pay contact works normally."
        )
    }
}
