package com.mcpay.ui.home

import com.mcpay.data.db.TransactionRail
import com.mcpay.domain.CheckBalanceStatus
import com.mcpay.domain.HistoryLogic
import com.mcpay.util.AmountUtils
import java.util.Locale

data class UssdOutcomeSheetState(
    val title: String = "PAYMENT RESULT",
    val payeeDisplay: String,
    val formattedAmount: String?,
    val promptText: String,
    val subtitleText: String = "USSD payments have no bank SMS. Your answer confirms this payment.",
    val yesButtonText: String = "YES, PAID",
    val noButtonText: String = "NO, IT FAILED OR I CANCELLED",
    val notSureButtonText: String = "NOT SURE",
    val isIvr: Boolean = false,
    val requiresAmountFollowUp: Boolean,
)

/**
 * Action to perform when "CHECK BALANCE" is clicked.
 */
enum class CheckBalanceAction {
    SHOW_DISABLED_DIALOG,
    SHOW_WARNING_DIALOG,
    PROCEED_TO_CALL,
}

object HomeController {

    /**
     * Formats bank name for the Hero card:
     * - Blank or empty -> "NO BANK LINKED"
     * - Otherwise -> bank name in letter-spaced uppercase
     */
    fun formatBankDisplayName(bank: String?): String {
        val trimmed = bank?.trim().orEmpty()
        return if (trimmed.isEmpty()) {
            "NO BANK LINKED"
        } else {
            trimmed.uppercase(Locale.getDefault())
        }
    }

    /**
     * Determines which action to take when the user taps "CHECK BALANCE".
     */
    fun determineCheckBalanceAction(status: CheckBalanceStatus): CheckBalanceAction {
        return when {
            !status.enabled -> CheckBalanceAction.SHOW_DISABLED_DIALOG
            status.warning != null -> CheckBalanceAction.SHOW_WARNING_DIALOG
            else -> CheckBalanceAction.PROCEED_TO_CALL
        }
    }

    /**
     * Formats the prompt text for the outcome dialog (USSD or IVR).
     */
    fun formatUssdPrompt(
        amountPaise: Long?,
        expectedAmountPaise: Long?,
        payeeDisplay: String,
        rail: TransactionRail = TransactionRail.USSD,
    ): String {
        val rememberedAmount = amountPaise ?: expectedAmountPaise
        val amountDisplay = rememberedAmount?.takeIf { it > 0 }?.let { AmountUtils.formatRupees(it) }
        return if (rail == TransactionRail.IVR) {
            if (!amountDisplay.isNullOrBlank()) {
                "Did your payment of $amountDisplay to $payeeDisplay succeed?"
            } else {
                "Did your payment to $payeeDisplay succeed?"
            }
        } else {
            if (!amountDisplay.isNullOrBlank()) {
                "Did your payment of $amountDisplay to $payeeDisplay succeed in the USSD dialer?"
            } else {
                "Did your payment to $payeeDisplay succeed in the USSD dialer?"
            }
        }
    }

    /**
     * Pure presentation state for the Home outcome bottom sheet (USSD and IVR).
     */
    fun buildUssdOutcomeSheetState(
        rail: TransactionRail,
        amountPaise: Long?,
        expectedAmountPaise: Long?,
        payeeDisplay: String,
    ): UssdOutcomeSheetState {
        val rememberedAmount = amountPaise ?: expectedAmountPaise
        val knownPaise = rememberedAmount?.takeIf { it > 0L }
        val formattedAmount = knownPaise?.let { HistoryLogic.formatHistoryAmount(it) }
        val isIvr = rail == TransactionRail.IVR

        return UssdOutcomeSheetState(
            payeeDisplay = payeeDisplay,
            formattedAmount = formattedAmount,
            promptText = formatUssdPrompt(amountPaise, expectedAmountPaise, payeeDisplay, rail),
            subtitleText = if (isIvr) {
                "The bank calls you back after the first call. Answer after the second call."
            } else {
                "USSD payments have no bank SMS. Your answer confirms this payment."
            },
            notSureButtonText = if (isIvr) "NOT YET" else "NOT SURE",
            isIvr = isIvr,
            requiresAmountFollowUp = knownPaise == null,
        )
    }
}
