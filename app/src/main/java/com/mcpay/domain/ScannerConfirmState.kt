package com.mcpay.domain

import com.mcpay.util.AmountUtils

enum class ConfirmActionType {
    ALLOW_USSD, // Primary lime button "Continue" + "Scan again"
    ROUTE_IVR,  // Primary lime button "Continue" (opens Pay Contact with ivrPhone) + "Scan again"
    BLOCKED     // "Scan again" + "Close" (no Continue button)
}

data class ConfirmCardState(
    val upiId: String,
    val payeeName: String?,
    val amountHint: String?,
    val merchantWarning: String?,
    val gateWarning: String?,
    val actionType: ConfirmActionType,
    val explanationText: String?,
    val ivrPhone: String? = null,
    val expectedAmountPaise: Long? = null,
    val phonePart: String? = null
)

object ScannerConfirmBuilder {

    /**
     * Pure function to determine the confirm card state given the parsed UPI QR and carrier gate result.
     * Per Phase 3 Spec Section 11 (Step 3.2).
     */
    fun buildConfirmState(parsedQr: UpiQr, gateResult: GateResult): ConfirmCardState {
        val amountHint = parsedQr.expectedAmountPaise?.let {
            "The QR asks for ${AmountUtils.formatRupees(it)}"
        }

        val merchantWarning = if (parsedQr.looksLikeMerchant) {
            "This looks like a shop QR. USSD may not accept it. Continue anyway?"
        } else {
            null
        }

        val phonePart = RailCompatibilityGate.extractPhoneNumberFromUpiId(parsedQr.upiId)

        return when (gateResult) {
            is GateResult.Allow -> {
                when (val rail = gateResult.rail) {
                    is GateRail.USSD -> {
                        ConfirmCardState(
                            upiId = parsedQr.upiId,
                            payeeName = parsedQr.name,
                            amountHint = amountHint,
                            merchantWarning = merchantWarning,
                            gateWarning = gateResult.warning,
                            actionType = ConfirmActionType.ALLOW_USSD,
                            explanationText = null,
                            ivrPhone = null,
                            expectedAmountPaise = parsedQr.expectedAmountPaise,
                            phonePart = phonePart
                        )
                    }
                    is GateRail.IVR -> {
                        ConfirmCardState(
                            upiId = parsedQr.upiId,
                            payeeName = parsedQr.name,
                            amountHint = amountHint,
                            merchantWarning = merchantWarning,
                            gateWarning = gateResult.warning,
                            actionType = ConfirmActionType.ROUTE_IVR,
                            explanationText = "Your carrier doesn't support USSD. This ID has a mobile number, so MC'pay will pay it with the call method.",
                            ivrPhone = rail.phoneNumber,
                            expectedAmountPaise = parsedQr.expectedAmountPaise,
                            phonePart = phonePart
                        )
                    }
                }
            }
            is GateResult.Block -> {
                ConfirmCardState(
                    upiId = parsedQr.upiId,
                    payeeName = parsedQr.name,
                    amountHint = amountHint,
                    merchantWarning = merchantWarning,
                    gateWarning = null,
                    actionType = ConfirmActionType.BLOCKED,
                    explanationText = gateResult.reason,
                    ivrPhone = null,
                    expectedAmountPaise = parsedQr.expectedAmountPaise,
                    phonePart = phonePart
                )
            }
        }
    }
}
