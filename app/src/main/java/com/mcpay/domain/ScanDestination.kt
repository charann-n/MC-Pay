package com.mcpay.domain

/**
 * Result of evaluating a scanned UPI QR code against the user's carrier (UI_REDESIGN_SPEC.md §5.6, §4).
 */
sealed interface ScanDestination {
    data class Blocked(val reason: String) : ScanDestination
    data class GoToAmount(
        val payee: PayeeTarget,
        val methods: List<PayMethodOption>,
        val notes: List<String> = emptyList(),
    ) : ScanDestination
}

/**
 * Pure decision functions for routing scanned QR codes to Amount or Blocked screens.
 * Contains no Android types.
 */
object ScanDestinationBuilder {

    fun buildScanDestination(parsedQr: UpiQr, carrier: String): ScanDestination {
        val gateResult = RailCompatibilityGate.gate(carrier, parsedQr.upiId)
        val phonePart = RailCompatibilityGate.extractPhoneNumberFromUpiId(parsedQr.upiId)

        val merchantWarning = if (parsedQr.looksLikeMerchant) {
            "This looks like a shop QR. USSD may not accept it. Continue anyway?"
        } else null

        val carrierWarning = when (gateResult) {
            is GateResult.Allow -> gateResult.warning
            is GateResult.Block -> null
        }

        val notes = listOfNotNull(merchantWarning, carrierWarning)
        val prefilledRupees = parsedQr.expectedAmountPaise?.let { it / 100L }

        return when (gateResult) {
            is GateResult.Block -> {
                ScanDestination.Blocked(gateResult.reason)
            }
            is GateResult.Allow -> {
                if (phonePart != null) {
                    // Number-style UPI ID: same two options as Pay Contact from payMethodOptions(carrier)
                    val methods = payMethodOptions(carrier)
                    val payee = PayeeTarget(
                        key = phonePart,
                        name = parsedQr.name,
                        phone = phonePart,
                        upiId = parsedQr.upiId,
                        prefilledRupees = prefilledRupees,
                        merchantWarning = merchantWarning,
                        carrierWarning = carrierWarning
                    )
                    ScanDestination.GoToAmount(
                        payee = payee,
                        methods = methods,
                        notes = notes
                    )
                } else {
                    // Name-style UPI ID: only USSD (UPI ID) is allowed (only reached on Airtel / Other)
                    val ussdMethod = PayMethodOption(
                        method = PayContactMethod.USSD,
                        enabled = true,
                        reason = null,
                        warning = carrierWarning
                    )
                    val payee = PayeeTarget(
                        key = parsedQr.upiId,
                        name = parsedQr.name,
                        phone = null,
                        upiId = parsedQr.upiId,
                        prefilledRupees = prefilledRupees,
                        merchantWarning = merchantWarning,
                        carrierWarning = carrierWarning
                    )
                    ScanDestination.GoToAmount(
                        payee = payee,
                        methods = listOf(ussdMethod),
                        notes = notes
                    )
                }
            }
        }
    }
}
