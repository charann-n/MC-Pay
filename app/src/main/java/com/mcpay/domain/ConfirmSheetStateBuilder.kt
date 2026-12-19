package com.mcpay.domain

/**
 * Presentation model for the NoirConfirmSheet.
 */
data class ConfirmSheetState(
    val payeeName: String?,
    val payeePhone: String?,
    val payeeUpiId: String? = null,
    val payeeDisplayName: String,
    val amountRupees: Long,
    val bankDisplayName: String,
    val isNameStyleUpi: Boolean = false,
    val ussdOption: PayMethodOption,
    val ivrOption: PayMethodOption,
    val dualSimReminder: String = "This call goes out on your default SIM. Make sure it is the SIM linked to your bank."
)

/**
 * Pure builder creating the presentation state for the Confirm sheet based on carrier, bank, and payee.
 */
object ConfirmSheetStateBuilder {

    fun buildConfirmSheetState(
        carrier: String,
        bankName: String?,
        payeeName: String?,
        payeePhone: String?,
        amountRupees: Long,
        payeeUpiId: String? = null,
    ): ConfirmSheetState {
        val isNameStyleUpi = !payeeUpiId.isNullOrBlank() && payeePhone.isNullOrBlank()

        val options = payMethodOptions(carrier)
        val ussd = options.firstOrNull { it.method == PayContactMethod.USSD }
            ?: PayMethodOption(PayContactMethod.USSD, enabled = false, reason = "USSD not available")
        val ivr = options.firstOrNull { it.method == PayContactMethod.IVR }
            ?: PayMethodOption(PayContactMethod.IVR, enabled = true)

        val bankClean = bankName?.trim().orEmpty()
        val bankDisplay = if (bankClean.isEmpty()) "NO BANK LINKED" else bankClean

        val displayName = when {
            !payeeName.isNullOrBlank() -> payeeName
            !payeePhone.isNullOrBlank() -> payeePhone
            !payeeUpiId.isNullOrBlank() -> payeeUpiId
            else -> "Payee"
        }

        return ConfirmSheetState(
            payeeName = payeeName?.takeIf { it.isNotBlank() },
            payeePhone = payeePhone,
            payeeUpiId = payeeUpiId,
            payeeDisplayName = displayName,
            amountRupees = amountRupees,
            bankDisplayName = bankDisplay,
            isNameStyleUpi = isNameStyleUpi,
            ussdOption = ussd,
            ivrOption = ivr
        )
    }

    // Overload for phone-only callers
    fun buildConfirmSheetState(
        carrier: String,
        bankName: String?,
        payeeName: String?,
        payeePhone: String,
        amountRupees: Long
    ): ConfirmSheetState = buildConfirmSheetState(
        carrier = carrier,
        bankName = bankName,
        payeeName = payeeName,
        payeePhone = payeePhone,
        amountRupees = amountRupees,
        payeeUpiId = null
    )
}
