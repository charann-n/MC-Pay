package com.mcpay.domain

import android.content.Intent
import android.net.Uri

data class DialIntentSpec(
    val action: String,
    val dataString: String,
)

enum class PreDialPromptKind {
    IVR,
    USSD_DIRECT_MOBILE,
    USSD_UPI_ID,
}

data class PreDialPromptSpec(
    val title: String,
    val message: String,
    val buttonText: String = "Open dialer",
)

/**
 * Pure shared dial intent specification builder.
 * Constructs exact ACTION_DIAL intent specs for USSD and IVR actions across the app.
 */
object DialIntentBuilder {

    const val ACTION_CALL = "android.intent.action.CALL"
    const val ACTION_DIAL = "android.intent.action.DIAL"

    const val RAW_USSD_SEND_TO_UPI_ID = "*99*1*3#"
    const val RAW_USSD_CHECK_BALANCE = "*99*3#"
    const val RAW_USSD_DEREGISTER = "*99#"
    const val RAW_IVR_HELPLINE = IvrDialStringBuilder.IVR_NUMBER

    data class TelUriParts(
        val schemeSpecificPart: String,
        val uriString: String,
    )

    /**
     * Pure JVM representation of Android's Uri.fromParts("tel", rawCode, null).
     * Never double-encodes; rawCode must keep literal '#' (never pre-encoded '%23').
     */
    fun buildTelUriParts(rawCode: String): TelUriParts {
        val clean = rawCode.removePrefix("tel:").trim()
        val encoded = buildString(clean.length + 8) {
            for (ch in clean) {
                when {
                    ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch in "_-!.~'()*" -> append(ch)
                    else -> {
                        val bytes = ch.toString().toByteArray(Charsets.UTF_8)
                        for (b in bytes) {
                            append('%')
                            val hex = (b.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0')
                            append(hex)
                        }
                    }
                }
            }
        }
        return TelUriParts(
            schemeSpecificPart = clean,
            uriString = "tel:$encoded",
        )
    }

    fun buildRawUssdDirectMobileCode(rawNumber: String, amountRupees: Long): Result<String> {
        val cleanNumberResult = IvrDialStringBuilder.cleanAndValidateNumber(rawNumber)
        if (cleanNumberResult.isFailure) {
            return Result.failure(cleanNumberResult.exceptionOrNull() ?: IllegalArgumentException("Invalid mobile number."))
        }
        val cleanNumber = cleanNumberResult.getOrThrow()
        when (validatePaymentAmount(amountRupees)) {
            AmountCheck.Zero -> return Result.failure(IllegalArgumentException("Amount must be greater than 0"))
            AmountCheck.TooLarge -> return Result.failure(
                IllegalArgumentException("Amount cannot exceed ₹${formatIndianNumber(MAX_PAYMENT_RUPEES)}")
            )
            AmountCheck.Valid -> Unit
        }
        return Result.success("*99*1*1*$cleanNumber*$amountRupees*1#")
    }

    fun buildRawIvrCode(rawNumber: String, amountRupees: Long): Result<String> {
        val cleanNumberResult = IvrDialStringBuilder.cleanAndValidateNumber(rawNumber)
        if (cleanNumberResult.isFailure) {
            return Result.failure(cleanNumberResult.exceptionOrNull() ?: IllegalArgumentException("Invalid mobile number."))
        }
        val cleanNumber = cleanNumberResult.getOrThrow()
        when (validatePaymentAmount(amountRupees)) {
            AmountCheck.Zero -> return Result.failure(IllegalArgumentException("Amount must be greater than 0"))
            AmountCheck.TooLarge -> return Result.failure(
                IllegalArgumentException("Amount cannot exceed ₹${formatIndianNumber(MAX_PAYMENT_RUPEES)}")
            )
            AmountCheck.Valid -> Unit
        }
        return Result.success("${IvrDialStringBuilder.IVR_NUMBER},,1,$cleanNumber,,$amountRupees,,1")
    }

    fun resolveAction(hasCallPermission: Boolean): String {
        return if (hasCallPermission) ACTION_CALL else ACTION_DIAL
    }

    fun buildPreDialPrompt(kind: PreDialPromptKind): PreDialPromptSpec {
        return when (kind) {
            PreDialPromptKind.IVR -> PreDialPromptSpec(
                title = "OPEN DIALER",
                message = "Press the green call button. When that call ends, the bank calls you back: press 1, then type your UPI PIN. Come back here and confirm.",
            )
            PreDialPromptKind.USSD_DIRECT_MOBILE -> PreDialPromptSpec(
                title = "OPEN DIALER",
                message = "Press call. Type your UPI PIN in the box. Come back here and confirm.",
            )
            PreDialPromptKind.USSD_UPI_ID -> PreDialPromptSpec(
                title = "OPEN DIALER",
                message = "UPI ID copied. Press call. In the box: paste the UPI ID, enter the amount, 1, then your PIN. Come back here and confirm.",
            )
        }
    }

    /**
     * Builds the exact ACTION_DIAL intent spec for direct-mobile USSD payments:
     * tel:*99*1*1*<10 digits>*<rupees>*1%23
     */
    fun buildUssdDirectMobileIntentSpec(
        rawNumber: String,
        amountRupees: Long,
        hasCallPermission: Boolean = false,
    ): Result<DialIntentSpec> {
        val cleanNumberResult = IvrDialStringBuilder.cleanAndValidateNumber(rawNumber)
        if (cleanNumberResult.isFailure) {
            return Result.failure(cleanNumberResult.exceptionOrNull() ?: IllegalArgumentException("Invalid mobile number."))
        }
        val cleanNumber = cleanNumberResult.getOrThrow()
        when (validatePaymentAmount(amountRupees)) {
            AmountCheck.Zero -> return Result.failure(IllegalArgumentException("Amount must be greater than 0"))
            AmountCheck.TooLarge -> return Result.failure(
                IllegalArgumentException("Amount cannot exceed ₹${formatIndianNumber(MAX_PAYMENT_RUPEES)}")
            )
            AmountCheck.Valid -> Unit
        }

        val dataString = "tel:*99*1*1*$cleanNumber*$amountRupees*1%23"
        return Result.success(DialIntentSpec(resolveAction(hasCallPermission), dataString))
    }

    /**
     * Builds the intent spec for IVR payments:
     * tel:08045163666,,1,<10 digits>,,<rupees>,,1
     */
    fun buildIvrIntentSpec(
        rawNumber: String,
        amountRupees: Long,
        hasCallPermission: Boolean = false,
    ): Result<DialIntentSpec> {
        val cleanNumberResult = IvrDialStringBuilder.cleanAndValidateNumber(rawNumber)
        if (cleanNumberResult.isFailure) {
            return Result.failure(cleanNumberResult.exceptionOrNull() ?: IllegalArgumentException("Invalid mobile number."))
        }
        val cleanNumber = cleanNumberResult.getOrThrow()
        when (validatePaymentAmount(amountRupees)) {
            AmountCheck.Zero -> return Result.failure(IllegalArgumentException("Amount must be greater than 0"))
            AmountCheck.TooLarge -> return Result.failure(
                IllegalArgumentException("Amount cannot exceed ₹${formatIndianNumber(MAX_PAYMENT_RUPEES)}")
            )
            AmountCheck.Valid -> Unit
        }

        val dialResult = IvrDialStringBuilder.buildIvrDialString(cleanNumber, amountRupees.toString())
        return when (dialResult) {
            is IvrDialResult.Success -> Result.success(DialIntentSpec(resolveAction(hasCallPermission), dialResult.dialString))
            is IvrDialResult.Error -> Result.failure(IllegalArgumentException(dialResult.reason))
        }
    }

    /**
     * Builds intent spec for *99*3# check balance.
     */
    fun buildUssdCheckBalanceIntentSpec(hasCallPermission: Boolean = false): DialIntentSpec {
        return DialIntentSpec(resolveAction(hasCallPermission), "tel:*99*3%23")
    }

    /**
     * Builds intent spec for *99*1*3# send to UPI ID.
     */
    fun buildUssdSendToUpiIdIntentSpec(hasCallPermission: Boolean = false): DialIntentSpec {
        return DialIntentSpec(resolveAction(hasCallPermission), "tel:*99*1*3%23")
    }

    /**
     * Builds intent spec for *99# USSD deregistration.
     */
    fun buildUssdDeregisterIntentSpec(hasCallPermission: Boolean = false): DialIntentSpec {
        return DialIntentSpec(resolveAction(hasCallPermission), "tel:*99%23")
    }

    /**
     * Builds intent spec for 08045163666 IVR helpline.
     */
    fun buildIvrHelplineIntentSpec(hasCallPermission: Boolean = false): DialIntentSpec {
        return DialIntentSpec(resolveAction(hasCallPermission), "tel:${IvrDialStringBuilder.IVR_NUMBER}")
    }

    /**
     * Constructs an Android Intent with FLAG_ACTIVITY_NEW_TASK from a DialIntentSpec.
     */
    fun buildIntent(spec: DialIntentSpec): Intent {
        return Intent(spec.action, Uri.parse(spec.dataString)).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
    }

    /**
     * Decodes the data string (e.g. %23 -> #) for unit tests and inspection.
     */
    fun decodeDataString(dataString: String): String {
        return dataString.replace("%23", "#").replace("%2C", ",").replace("%2c", ",")
    }
}
