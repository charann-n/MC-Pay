package com.mcpay.domain

import com.mcpay.data.db.Transaction
import com.mcpay.data.db.TransactionStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class DateSection(
    val label: String,
    val items: List<Transaction>,
)

data class PersonHistoryRow(
    val payeeKey: String,
    val displayName: String,
    val subtitle: String,
    val paymentCount: Int,
    val totalSentPaise: Long,
    val hasUnknownAmountsOnly: Boolean,
    val latestTimestamp: Long,
)

/**
 * Pure domain helpers for History, People aggregation, date grouping, and Indian currency formatting.
 * Contains zero Android or Compose UI dependencies.
 */
object HistoryLogic {

    private val shortMonthNames = arrayOf(
        "JAN", "FEB", "MAR", "APR", "MAY", "JUN",
        "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"
    )

    private val titleMonthNames = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    /**
     * Computes uppercase section header label ("TODAY", "YESTERDAY", "3 NOV", or "3 NOV 2025")
     * using calendar day boundaries in [zone].
     */
    fun formatHistoryDateHeader(
        timestampMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val today: LocalDate = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val txDate: LocalDate = Instant.ofEpochMilli(timestampMs).atZone(zone).toLocalDate()

        return when {
            txDate == today -> "TODAY"
            txDate == today.minusDays(1) -> "YESTERDAY"
            txDate.year == today.year -> "${txDate.dayOfMonth} ${shortMonthNames[txDate.monthValue - 1]}"
            else -> "${txDate.dayOfMonth} ${shortMonthNames[txDate.monthValue - 1]} ${txDate.year}"
        }
    }

    /**
     * Groups [transactions] into date sections ("TODAY", "YESTERDAY", "3 NOV", "3 NOV 2025"),
     * keeping both sections and items inside each section ordered newest first.
     */
    fun groupPaymentsByDate(
        transactions: List<Transaction>,
        nowMs: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<DateSection> {
        if (transactions.isEmpty()) return emptyList()
        val sorted = transactions.sortedByDescending { it.timestamp }
        val grouped = LinkedHashMap<String, MutableList<Transaction>>()
        for (tx in sorted) {
            val label = formatHistoryDateHeader(tx.timestamp, nowMs, zone)
            grouped.getOrPut(label) { mutableListOf() }.add(tx)
        }
        return grouped.entries.map { (label, list) -> DateSection(label = label, items = list) }
    }

    /**
     * Aggregates [transactions] into one row per `payeeKey`, computing:
     * - displayName via [nameResolver] called on the latest transaction for that key
     * - total number of payments (all statuses)
     * - total of SUCCESS amounts in paise (skipping unknown/null amounts)
     * Sorted by most recent payment first.
     */
    fun buildPeopleRows(
        transactions: List<Transaction>,
        nameResolver: (Transaction) -> String,
    ): List<PersonHistoryRow> {
        if (transactions.isEmpty()) return emptyList()
        val grouped = transactions.groupBy { it.payeeKey }
        return grouped.map { (key, list) ->
            val sortedList = list.sortedByDescending { it.timestamp }
            val latestTx = sortedList.first()
            val displayName = nameResolver(latestTx)
            val subtitle = formatPayeeSubtitle(key, latestTx.payeePhone)

            val successTxs = sortedList.filter { it.status == TransactionStatus.SUCCESS }
            val successWithAmount = successTxs.filter { it.amountPaise != null }
            val totalSent = successWithAmount.sumOf { it.amountPaise ?: 0L }
            val unknownOnly = successTxs.isNotEmpty() && successWithAmount.isEmpty()

            PersonHistoryRow(
                payeeKey = key,
                displayName = displayName,
                subtitle = subtitle,
                paymentCount = sortedList.size,
                totalSentPaise = totalSent,
                hasUnknownAmountsOnly = unknownOnly,
                latestTimestamp = latestTx.timestamp,
            )
        }.sortedByDescending { it.latestTimestamp }
    }

    fun formatPayeeSubtitle(payeeKey: String, payeePhone: String?): String {
        val normalized = if (!payeeKey.contains('@')) {
            ContactFunnelLogic.normalizeIndianMobile(payeeKey)
                ?: ContactFunnelLogic.normalizeIndianMobile(payeePhone ?: "")
        } else null
        return if (normalized != null) {
            "${normalized.substring(0, 5)} ${normalized.substring(5)}"
        } else {
            payeeKey
        }
    }

    /**
     * Formats an amount in paise with Indian digit grouping (e.g. 120000L -> "₹1,200", 25050L -> "₹250.50"),
     * or returns "Amount unknown" if null or <= 0.
     */
    fun formatHistoryAmount(amountPaise: Long?): String {
        if (amountPaise == null || amountPaise <= 0L) return "Amount unknown"
        val rupees = amountPaise / 100L
        val paise = amountPaise % 100L
        return if (paise == 0L) {
            "₹${formatIndianNumber(rupees)}"
        } else {
            "₹${formatIndianNumber(rupees)}.${paise.toString().padStart(2, '0')}"
        }
    }

    /**
     * Formats total sent in paise for People/Person History summaries.
     * Note: 0L total when there are no successful non-null payments renders "₹0" unless [unknownOnly] is true.
     */
    fun formatTotalSentAmount(totalSentPaise: Long, unknownOnly: Boolean): String {
        if (unknownOnly) return "Amount unknown"
        if (totalSentPaise == 0L) return "₹0"
        return formatHistoryAmount(totalSentPaise)
    }

    fun formatTimeCaps(timestampMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        return Instant.ofEpochMilli(timestampMs).atZone(zone).format(timeFormatter).uppercase(Locale.US)
    }

    fun formatDetailDate(timestampMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(timestampMs).atZone(zone).toLocalDate()
        return "${date.dayOfMonth} ${titleMonthNames[date.monthValue - 1]} ${date.year}"
    }
}

fun groupPaymentsByDate(
    transactions: List<Transaction>,
    nowMs: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): List<DateSection> = HistoryLogic.groupPaymentsByDate(transactions, nowMs, zone)

fun buildPeopleRows(
    transactions: List<Transaction>,
    nameResolver: (Transaction) -> String,
): List<PersonHistoryRow> = HistoryLogic.buildPeopleRows(transactions, nameResolver)
