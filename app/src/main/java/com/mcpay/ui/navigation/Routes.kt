package com.mcpay.ui.navigation

/**
 * All screen routes in the app, gathered in one place.
 * Each route is just a simple string constant.
 */
object Routes {
    const val SETUP = "setup"
    const val HOME = "home"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val RESULT = "result/{transactionId}"
    const val PAYMENT_DETAIL = "payment_detail/{transactionId}"
    const val PERSON_HISTORY = "person_history/{phone}"
    const val SCAN_QR = "scan_qr"
    const val MY_QR = "my_qr"
    const val TO_CONTACT = "to_contact"
    const val TO_NUMBER = "to_number"
    const val AMOUNT = "amount?phone={phone}&name={name}&upiId={upiId}&prefillAmount={prefillAmount}&merchant={merchant}"

    fun resultRoute(transactionId: Long): String = "result/$transactionId"
    fun paymentDetailRoute(transactionId: Long): String = "payment_detail/$transactionId"
    fun personHistoryRoute(key: String): String = "person_history/${java.net.URLEncoder.encode(key, java.nio.charset.StandardCharsets.UTF_8.name())}"
    fun amountRoute(
        phone: String? = null,
        name: String? = null,
        upiId: String? = null,
        prefillAmount: Long? = null,
        merchant: Boolean? = null,
    ): String {
        val params = mutableListOf<String>()
        val cleanPhone = if (!phone.isNullOrBlank()) {
            com.mcpay.domain.ContactFunnelLogic.normalizeIndianMobile(phone) ?: phone.filter { it.isDigit() }
        } else null
        if (!cleanPhone.isNullOrBlank()) params.add("phone=${java.net.URLEncoder.encode(cleanPhone, java.nio.charset.StandardCharsets.UTF_8.name())}")
        if (!name.isNullOrBlank()) params.add("name=${java.net.URLEncoder.encode(name, java.nio.charset.StandardCharsets.UTF_8.name())}")
        if (!upiId.isNullOrBlank()) params.add("upiId=${java.net.URLEncoder.encode(upiId, java.nio.charset.StandardCharsets.UTF_8.name())}")
        if (prefillAmount != null) params.add("prefillAmount=$prefillAmount")
        if (merchant == true) params.add("merchant=true")
        return if (params.isNotEmpty()) "amount?${params.joinToString("&")}" else "amount"
    }
}
