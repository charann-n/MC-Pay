package com.mcpay.domain

/**
 * Returns an advisory warning message for carriers with known USSD limitations,
 * or null if the carrier is fully supported (Airtel).
 * Vi, BSNL, MTNL and legacy OTHER return the untested-carrier warning.
 */
fun carrierWarning(carrier: String): String? {
    val normalized = carrier.trim()
    return when {
        normalized.equals("Airtel", ignoreCase = true) -> null
        normalized.equals("Jio", ignoreCase = true) -> {
            "Jio reportedly doesn't support USSD (*99#). With this SIM, Scan QR only works for UPI IDs that contain a mobile number, and those are paid with the call method. Pay contact (by mobile number) works normally."
        }
        else -> {
            "MC'pay's USSD hasn't been tested on your carrier. Scan QR may not work. Pay contact works normally."
        }
    }
}
