package com.mcpay.domain

/**
 * Pure Kotlin functions for preparing dialer URIs (Step 10).
 * Prepares "tel:" URIs suitable for ACTION_DIAL intents without Android dependencies.
 */
object DialerUriBuilder {

    const val USSD_DEREGISTER = "*99#"
    const val USSD_SEND_TO_UPI_ID = "*99*1*3#"
    const val USSD_CHECK_BALANCE = "*99*3#"
    const val IVR_HELPLINE_NUMBER = IvrDialStringBuilder.IVR_NUMBER

    /**
     * Prepares a tel: URI string suitable for ACTION_DIAL.
     * Trims leading/trailing whitespace and encodes '#' as '%23'
     * so that Android dialers do not drop the fragment/USSD termination.
     */
    fun buildDialerUri(rawNumberOrUssd: String): String {
        val trimmed = rawNumberOrUssd.trim()
        val encoded = trimmed.replace("#", "%23")
        return "tel:$encoded"
    }

    /**
     * Prepares the dialer URI for *99# USSD deregistration.
     */
    fun buildUssdUri(): String = buildDialerUri(USSD_DEREGISTER)

    /**
     * Prepares the dialer URI for 08045163666 IVR helpline.
     */
    fun buildIvrUri(): String = buildDialerUri(IVR_HELPLINE_NUMBER)

    /**
     * Prepares the dialer URI for *99*1*3# USSD send to UPI ID path.
     */
    fun buildUssdSendToUpiIdUri(): String = buildDialerUri(USSD_SEND_TO_UPI_ID)

    /**
     * Prepares the dialer URI for *99*3# USSD check balance.
     */
    fun buildUssdCheckBalanceUri(): String = buildDialerUri(USSD_CHECK_BALANCE)

    /**
     * Prepares the direct USSD dial URI for a 10-digit mobile number:
     * *99*1*1*<mobile>*<amount>*1#
     * Takes the user directly to the UPI PIN prompt in USSD.
     */
    fun buildUssdDirectMobileSendUri(mobileNumber: String, amountRupees: String): String {
        val cleanNumber = mobileNumber.filter { it.isDigit() }.takeLast(10)
        val cleanAmount = amountRupees.filter { it.isDigit() }
        val rawUssd = "*99*1*1*$cleanNumber*$cleanAmount*1#"
        return buildDialerUri(rawUssd)
    }

    /**
     * Builds direct-mobile USSD URI if input number and amount pass validation:
     * - Exactly 10 digits starting with 6, 7, 8, 9
     * - Amount in rupees > 0
     * Returns null if invalid.
     */
    fun buildValidatedUssdDirectMobileUri(rawNumber: String, amountRupees: Long): String? {
        if (validatePaymentAmount(amountRupees) != AmountCheck.Valid) return null
        val cleanNumber = IvrDialStringBuilder.cleanAndValidateNumber(rawNumber).getOrNull() ?: return null
        return buildUssdDirectMobileSendUri(cleanNumber, amountRupees.toString())
    }
}

/**
 * Top-level convenience pure function matching Step 10 specification.
 */
fun buildDialerUri(rawNumberOrUssd: String): String = DialerUriBuilder.buildDialerUri(rawNumberOrUssd)
