package com.mcpay.ui.result

import android.content.Context
import com.mcpay.data.db.Transaction
import com.mcpay.data.db.TransactionRail
import com.mcpay.data.db.TransactionStatus
import com.mcpay.data.repository.TransactionRepository
import com.mcpay.domain.HistoryLogic
import com.mcpay.ui.noir.statusLabelFor
import com.mcpay.util.ContactUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.ZoneId

enum class ResultMarkType {
    SENT,
    UNKNOWN,
    CANCELLED,
}

data class ResultPresentationState(
    val markType: ResultMarkType,
    val titleText: String,
    val amountText: String,
    val isAmountUnknown: Boolean,
    val payeeLine: String,
    val payeeSecondary: String?,
    val timeLine: String,
    val noteText: String?,
    val isUssdConfirmedByUser: Boolean,
    val statusAnnouncement: String,
)

sealed interface ResultUiState {
    data object Loading : ResultUiState
    data class Ready(val state: ResultPresentationState) : ResultUiState
}

/**
 * Pure display-name resolution matching Phase 3 name fallback order:
 * - Phone-number key -> saved contact name (if found) -> QR payeeName -> formatted phone number
 * - UPI ID key -> QR payeeName -> UPI ID key
 */
fun resolveResultDisplayName(
    transaction: Transaction,
    contactNameLookup: (String) -> String? = { null },
): String {
    if (ContactUtils.isPhoneNumber(transaction.payeeKey)) {
        val contactName = contactNameLookup(transaction.payeeKey)?.takeIf { it.isNotBlank() }?.trim()
        if (contactName != null) return contactName

        val qrName = transaction.payeeName?.takeIf { it.isNotBlank() }?.trim()
        if (qrName != null) return qrName

        return ContactUtils.formatPhoneNumber(transaction.payeeKey)
    } else {
        val qrName = transaction.payeeName?.takeIf { it.isNotBlank() }?.trim()
        if (qrName != null) return qrName

        return transaction.payeeKey.trim()
    }
}

/**
 * Pure presentation mapper for the Noir Result screen (Step U9.2).
 * Reuses statusLabelFor, HistoryLogic.formatHistoryAmount, and HistoryLogic date/time helpers.
 */
fun buildResultState(
    transaction: Transaction,
    displayName: String,
    now: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): ResultPresentationState {
    val labelInfo = statusLabelFor(transaction.status)
    val (markType, titleText) = when (transaction.status) {
        TransactionStatus.PENDING -> ResultMarkType.UNKNOWN to "In progress"
        else -> when (labelInfo.word) {
            "SENT" -> ResultMarkType.SENT to "Sent"
            "CANCELLED" -> ResultMarkType.CANCELLED to "Cancelled"
            "Failed" -> ResultMarkType.CANCELLED to "Failed"
            else -> ResultMarkType.UNKNOWN to "Couldn't confirm"
        }
    }

    val amountText = HistoryLogic.formatHistoryAmount(transaction.amountPaise)
    val isAmountUnknown = transaction.amountPaise == null || transaction.amountPaise <= 0L

    val datePart = HistoryLogic.formatHistoryDateHeader(transaction.timestamp, now, zone)
    val timePart = HistoryLogic.formatTimeCaps(transaction.timestamp, zone)
    val timeLine = "$datePart, $timePart"

    val isUssdConfirmed =
        transaction.rail == TransactionRail.USSD && transaction.status == TransactionStatus.SUCCESS

    val noteText: String? = when (transaction.status) {
        TransactionStatus.SUCCESS -> if (isUssdConfirmed) {
            "Confirmed by you. USSD payments have no bank SMS."
        } else {
            "Confirmed by you."
        }
        TransactionStatus.UNKNOWN -> if (transaction.rail == TransactionRail.USSD) {
            "USSD payments have no bank SMS. Check your bank balance."
        } else {
            "Couldn't confirm. Check your bank balance."
        }
        TransactionStatus.PENDING -> if (transaction.rail == TransactionRail.USSD) {
            "USSD payments have no bank SMS. Confirm in Payment detail."
        } else {
            "Confirm in Payment detail."
        }
        TransactionStatus.CANCELLED,
        TransactionStatus.FAILED -> null
    }

    val cleanDisplayName = displayName.trim()
    val payeeSecondary = resolvePayeeSecondary(transaction, cleanDisplayName)

    return ResultPresentationState(
        markType = markType,
        titleText = titleText,
        amountText = amountText,
        isAmountUnknown = isAmountUnknown,
        payeeLine = cleanDisplayName,
        payeeSecondary = payeeSecondary,
        timeLine = timeLine,
        noteText = noteText,
        isUssdConfirmedByUser = isUssdConfirmed,
        statusAnnouncement = "$titleText, $amountText",
    )
}

private fun resolvePayeeSecondary(
    transaction: Transaction,
    cleanDisplayName: String,
): String? {
    val upi = transaction.payeeUpiId?.takeIf { it.isNotBlank() }?.trim()
    if (upi != null && !upi.equals(cleanDisplayName, ignoreCase = true)) {
        return upi
    }

    if (ContactUtils.isPhoneNumber(transaction.payeeKey)) {
        val formatted = ContactUtils.formatPhoneNumber(transaction.payeeKey)
        if (formatted != cleanDisplayName) return formatted
    }

    val phone = transaction.payeePhone?.takeIf { it.isNotBlank() }?.trim()
    if (phone != null) {
        val formatted = ContactUtils.formatPhoneNumber(phone)
        if (formatted != cleanDisplayName) return formatted
    }

    val key = transaction.payeeKey.trim()
    if (key.isNotEmpty() && !key.equals(cleanDisplayName, ignoreCase = true) &&
        (!ContactUtils.isPhoneNumber(key) || ContactUtils.formatPhoneNumber(key) != cleanDisplayName)
    ) {
        return key
    }

    return null
}

/**
 * Plain controller loading a Transaction by ID and exposing [ResultUiState].
 * Never logs names, numbers, UPI IDs, or amounts.
 */
class ResultController(
    transactionFlow: Flow<Transaction?>,
    private val nameResolver: (Transaction) -> String,
    scope: CoroutineScope,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    private val zoneProvider: () -> ZoneId = { ZoneId.systemDefault() },
) {
    constructor(
        context: Context,
        transactionId: Long,
        transactionRepository: TransactionRepository?,
        scope: CoroutineScope,
    ) : this(
        transactionFlow = transactionRepository?.getTransactionByIdFlow(transactionId)
            ?: MutableStateFlow(null),
        nameResolver = { tx ->
            ContactUtils.resolveDisplayName(context, tx.payeeKey, tx.payeeName, tx.payeePhone)
        },
        scope = scope,
    )

    private val _uiState = MutableStateFlow<ResultUiState>(ResultUiState.Loading)
    val uiState: StateFlow<ResultUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            transactionFlow.collect { tx ->
                _uiState.value = if (tx == null) {
                    ResultUiState.Loading
                } else {
                    val name = nameResolver(tx)
                    ResultUiState.Ready(
                        buildResultState(
                            transaction = tx,
                            displayName = name,
                            now = nowProvider(),
                            zone = zoneProvider(),
                        )
                    )
                }
            }
        }
    }
}
