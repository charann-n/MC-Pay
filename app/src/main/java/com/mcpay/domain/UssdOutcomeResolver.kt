package com.mcpay.domain

import com.mcpay.data.db.TransactionRail
import com.mcpay.data.db.TransactionStatus

const val USSD_ANSWER_TIMEOUT_MS = 1_800_000L // 30 minutes
const val USSD_MIN_RESUME_DELAY_MS = 3_000L // 3 seconds
const val USSD_OVERLAY_MAX_MS = 300_000L // 5 minutes

sealed interface UssdUserAction {
    data class YesPaid(val amountRupees: Long? = null) : UssdUserAction
    data object NoFailedOrCancelled : UssdUserAction
    data object NotSure : UssdUserAction
    data object NotYet : UssdUserAction
    data object Dismissed : UssdUserAction
    data object CheckTimeout : UssdUserAction
    data class ResolveLaterYes(val amountRupees: Long? = null) : UssdUserAction
    data object ResolveLaterNo : UssdUserAction
}

data class UssdOutcomeInput(
    val rail: TransactionRail,
    val currentStatus: TransactionStatus,
    val elapsedSinceDialMs: Long,
    val alreadyPrompted: Boolean = false,
    val alreadyResolvedLater: Boolean = false,
    val existingAmountPaise: Long? = null,
)

data class UssdOutcomeResult(
    val newStatus: TransactionStatus,
    val newAmountPaise: Long?,
    val markPrompted: Boolean = false,
    val markResolvedLater: Boolean = false,
)

object UssdOutcomeResolver {

    /**
     * Determines whether the outcome dialog "Did your payment succeed?"
     * should be shown to the user.
     *
     * Rules:
     * - Applies to both USSD and IVR rails.
     * - Only for PENDING status.
     * - Only when elapsed time since dial >= 3 seconds (USSD_MIN_RESUME_DELAY_MS).
     * - At most ONCE per payment (alreadyPrompted must be false).
     */
    fun canShowDialog(
        rail: TransactionRail,
        currentStatus: TransactionStatus,
        elapsedSinceDialMs: Long,
        alreadyPrompted: Boolean,
    ): Boolean {
        if (currentStatus != TransactionStatus.PENDING) return false
        if (elapsedSinceDialMs < USSD_MIN_RESUME_DELAY_MS) return false
        if (alreadyPrompted) return false
        return true
    }

    /**
     * Determines whether the "Did this payment go through?" resolve-later card
     * should be shown on the Payment Detail screen.
     *
     * Rules:
     * - Applies to both USSD and IVR rails.
     * - Shown if status is UNKNOWN, or (PENDING and older than 3 seconds).
     * - Can be changed ONCE (alreadyResolvedLater must be false).
     * - SUCCESS and CANCELLED rows are final.
     */
    fun canShowResolveLater(
        rail: TransactionRail,
        currentStatus: TransactionStatus,
        elapsedSinceDialMs: Long,
        alreadyResolvedLater: Boolean = false,
    ): Boolean {
        if (alreadyResolvedLater) return false
        if (currentStatus == TransactionStatus.SUCCESS ||
            currentStatus == TransactionStatus.CANCELLED ||
            currentStatus == TransactionStatus.FAILED
        ) return false

        return when (currentStatus) {
            TransactionStatus.UNKNOWN -> true
            TransactionStatus.PENDING -> elapsedSinceDialMs >= USSD_MIN_RESUME_DELAY_MS
            else -> false
        }
    }

    /**
     * Pure function to resolve the payment outcome (USSD and IVR) based on user action or timeout.
     */
    fun resolveUssdOutcome(
        input: UssdOutcomeInput,
        action: UssdUserAction,
    ): UssdOutcomeResult {
        return when (action) {
            is UssdUserAction.YesPaid -> {
                val paise = if (action.amountRupees != null && action.amountRupees > 0) {
                    action.amountRupees * 100L
                } else {
                    input.existingAmountPaise
                }
                UssdOutcomeResult(
                    newStatus = TransactionStatus.SUCCESS,
                    newAmountPaise = paise,
                    markPrompted = true
                )
            }

            is UssdUserAction.NoFailedOrCancelled -> {
                UssdOutcomeResult(
                    newStatus = TransactionStatus.CANCELLED,
                    newAmountPaise = input.existingAmountPaise,
                    markPrompted = true
                )
            }

            is UssdUserAction.NotSure,
            is UssdUserAction.Dismissed -> {
                UssdOutcomeResult(
                    newStatus = TransactionStatus.UNKNOWN,
                    newAmountPaise = input.existingAmountPaise,
                    markPrompted = true
                )
            }

            is UssdUserAction.NotYet -> {
                UssdOutcomeResult(
                    newStatus = TransactionStatus.PENDING,
                    newAmountPaise = input.existingAmountPaise,
                    markPrompted = false,
                    markResolvedLater = false
                )
            }

            is UssdUserAction.CheckTimeout -> {
                if (input.currentStatus == TransactionStatus.PENDING && input.elapsedSinceDialMs >= USSD_ANSWER_TIMEOUT_MS) {
                    UssdOutcomeResult(
                        newStatus = TransactionStatus.UNKNOWN,
                        newAmountPaise = input.existingAmountPaise,
                        markPrompted = true
                    )
                } else {
                    UssdOutcomeResult(
                        newStatus = input.currentStatus,
                        newAmountPaise = input.existingAmountPaise,
                        markPrompted = input.alreadyPrompted
                    )
                }
            }

            is UssdUserAction.ResolveLaterYes -> {
                if (canShowResolveLater(input.rail, input.currentStatus, input.elapsedSinceDialMs, input.alreadyResolvedLater)) {
                    val paise = if (action.amountRupees != null && action.amountRupees > 0) {
                        action.amountRupees * 100L
                    } else {
                        input.existingAmountPaise
                    }
                    UssdOutcomeResult(
                        newStatus = TransactionStatus.SUCCESS,
                        newAmountPaise = paise,
                        markResolvedLater = true
                    )
                } else {
                    UssdOutcomeResult(
                        newStatus = input.currentStatus,
                        newAmountPaise = input.existingAmountPaise,
                        markResolvedLater = input.alreadyResolvedLater
                    )
                }
            }

            is UssdUserAction.ResolveLaterNo -> {
                if (canShowResolveLater(input.rail, input.currentStatus, input.elapsedSinceDialMs, input.alreadyResolvedLater)) {
                    UssdOutcomeResult(
                        newStatus = TransactionStatus.CANCELLED,
                        newAmountPaise = input.existingAmountPaise,
                        markResolvedLater = true
                    )
                } else {
                    UssdOutcomeResult(
                        newStatus = input.currentStatus,
                        newAmountPaise = input.existingAmountPaise,
                        markResolvedLater = input.alreadyResolvedLater
                    )
                }
            }
        }
    }
}

fun resolveUssdOutcome(input: UssdOutcomeInput, action: UssdUserAction): UssdOutcomeResult =
    UssdOutcomeResolver.resolveUssdOutcome(input, action)
