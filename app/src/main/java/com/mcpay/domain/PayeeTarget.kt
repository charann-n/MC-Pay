package com.mcpay.domain

/**
 * Common payee description for Amount and Confirm sheet flows.
 * Supports phone number payees (Step U2) and scanned QR payees (Step U4).
 */
data class PayeeTarget(
    val key: String,
    val name: String? = null,
    val phone: String? = null,
    val upiId: String? = null,
    val prefilledRupees: Long? = null,
    val merchantWarning: String? = null,
    val carrierWarning: String? = null,
) {
    val displayName: String
        get() = name ?: phone ?: upiId ?: key

    val isNameStyleUpi: Boolean
        get() = !upiId.isNullOrBlank() && phone.isNullOrBlank()
}
