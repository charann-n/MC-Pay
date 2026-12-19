package com.mcpay.domain

enum class PayContactMethod {
    USSD,
    IVR
}

data class PayMethodOption(
    val method: PayContactMethod,
    val enabled: Boolean,
    val reason: String? = null,
    val warning: String? = null
)

/**
 * Pure function determining available payment methods and their eligibility for a given carrier.
 * Per Polish Item 1 specification.
 */
fun payMethodOptions(carrier: String): List<PayMethodOption> {
    val normalized = carrier.trim()
    val isAirtel = normalized.equals("Airtel", ignoreCase = true)
    val isJio = normalized.equals("Jio", ignoreCase = true)

    val ussdOption = when {
        isAirtel -> PayMethodOption(
            method = PayContactMethod.USSD,
            enabled = true,
            reason = null,
            warning = null
        )
        isJio -> PayMethodOption(
            method = PayContactMethod.USSD,
            enabled = false,
            reason = "Jio reportedly doesn't support USSD (*99#). Use the call method.",
            warning = null
        )
        else -> PayMethodOption(
            method = PayContactMethod.USSD,
            enabled = true,
            reason = null,
            warning = "MC'pay's USSD hasn't been tested on your carrier. Scan QR may not work. Pay contact works normally."
        )
    }

    val ivrOption = PayMethodOption(
        method = PayContactMethod.IVR,
        enabled = true,
        reason = null,
        warning = null
    )

    return listOf(ussdOption, ivrOption)
}
