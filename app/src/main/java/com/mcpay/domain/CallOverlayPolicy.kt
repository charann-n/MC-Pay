package com.mcpay.domain

/**
 * Payment rail types used for tracking active session behavior.
 */
enum class PaymentRailType {
    IVR,
    USSD
}

/**
 * Payment paths across the app.
 */
enum class PaymentPath {
    IVR,
    USSD_UPI_ID,
    USSD_DIRECT_MOBILE
}

/**
 * Pure function determining whether a payment rail/path allows call-1 overlay,
 * volume lowering/restoring, entering IN_CALL_1, or call duration checks (< 5s rule).
 *
 * Rules:
 * - IVR: true (telephony call, overlay, volume adjustments, and 5s duration checks apply)
 * - USSD: false for all USSD paths (both UPI-ID path and direct-mobile path)
 */
fun allowsCallOverlayAndVolume(rail: PaymentRailType): Boolean = rail == PaymentRailType.IVR

fun allowsCallOverlayAndVolume(path: PaymentPath): Boolean = path == PaymentPath.IVR

fun allowsCallOverlayAndVolume(rail: com.mcpay.data.db.TransactionRail): Boolean =
    rail == com.mcpay.data.db.TransactionRail.IVR

fun allowsCallOverlayAndVolume(rail: String?): Boolean {
    if (rail == null) return false
    return rail.trim().equals("IVR", ignoreCase = true)
}
