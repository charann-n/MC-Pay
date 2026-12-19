package com.mcpay.ui.home

import com.mcpay.data.db.Transaction
import com.mcpay.data.db.TransactionStatus
import com.mcpay.ui.noir.StatusLabelInfo
import com.mcpay.ui.noir.statusLabelFor
import com.mcpay.util.AmountUtils
import com.mcpay.util.DateTimeUtils
import java.util.Locale

/**
 * Display model for each card in the Recent Payments horizontal strip on Noir Home.
 */
data class RecentPaymentCardModel(
    val id: Long,
    val status: TransactionStatus,
    val statusLabel: StatusLabelInfo,
    val amountText: String,
    val isAmountUnknown: Boolean,
    val displayName: String,
    val dateTimeLabel: String,
)

object RecentCardsBuilder {

    /**
     * Maps a list of [Transaction]s (up to 3, sorted newest first) to [RecentPaymentCardModel]s.
     *
     * Rules:
     * - Takes up to 3 transactions (newest first by timestamp).
     * - Status mapped via [statusLabelFor] (dot + word, NEVER "Failed").
     * - Amount: if amountPaise != null && amountPaise > 0 -> formatted as ₹X, isAmountUnknown = false;
     *   otherwise -> "Amount unknown", isAmountUnknown = true.
     * - Name resolved via [nameResolver].
     * - Date/time formatted via [relativeDateTimeFormatter], capitalized (e.g. "TODAY, 2:10 PM").
     */
    fun buildRecentCards(
        transactions: List<Transaction>,
        nameResolver: (Transaction) -> String,
        relativeDateTimeFormatter: (Long) -> String = { ts ->
            DateTimeUtils.formatRelativeDateTime(ts).uppercase(Locale.getDefault())
        }
    ): List<RecentPaymentCardModel> {
        return transactions
            .sortedByDescending { it.timestamp }
            .take(3)
            .map { tx ->
                val amount = tx.amountPaise
                val (amountText, isUnknown) = if (amount != null && amount > 0L) {
                    Pair(AmountUtils.formatRupees(amount), false)
                } else {
                    Pair("Amount unknown", true)
                }
                RecentPaymentCardModel(
                    id = tx.id,
                    status = tx.status,
                    statusLabel = statusLabelFor(tx.status),
                    amountText = amountText,
                    isAmountUnknown = isUnknown,
                    displayName = nameResolver(tx),
                    dateTimeLabel = relativeDateTimeFormatter(tx.timestamp)
                )
            }
    }
}
