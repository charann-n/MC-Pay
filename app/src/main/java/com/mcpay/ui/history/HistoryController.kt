package com.mcpay.ui.history

import com.mcpay.data.db.Transaction
import com.mcpay.data.db.TransactionStatus
import com.mcpay.domain.HistoryLogic
import com.mcpay.domain.HistorySearchMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.ZoneId

enum class HistoryTab {
    ALL,
    PEOPLE,
}

data class HistoryPaymentCardUi(
    val id: Long,
    val status: TransactionStatus,
    val displayName: String,
    val timeCapsLabel: String,
    val amountText: String,
    val isAmountUnknown: Boolean,
    val payeeKey: String,
)

data class HistoryDateSectionUi(
    val label: String,
    val items: List<HistoryPaymentCardUi>,
)

data class HistoryPersonUi(
    val payeeKey: String,
    val displayName: String,
    val subtitle: String,
    val paymentCount: Int,
    val totalSentText: String,
    val isTotalUnknown: Boolean,
)

data class HistoryUiState(
    val searchQuery: String = "",
    val selectedTab: HistoryTab = HistoryTab.ALL,
    val sections: List<HistoryDateSectionUi> = emptyList(),
    val peopleRows: List<HistoryPersonUi> = emptyList(),
    val hasAnyTransactions: Boolean = false,
    val emptyMessage: String? = null,
)

/**
 * Plain non-visual controller for NoirHistoryScreen (U6.2).
 * Contains zero Compose or Android UI types. Never logs query strings or payee data.
 */
class HistoryController(
    transactionsFlow: kotlinx.coroutines.flow.Flow<List<Transaction>>,
    private val nameResolver: (Transaction) -> String,
    private val scope: CoroutineScope,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    private val zoneProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val debounceMs: Long = 200L,
) {

    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    private var latestTransactions: List<Transaction> = emptyList()
    private var resolvedNamesById: Map<Long, String> = emptyMap()
    private var debouncedQuery: String = ""
    private var debounceJob: Job? = null

    init {
        scope.launch {
            transactionsFlow.collect { list ->
                latestTransactions = list
                resolvedNamesById = list.associate { tx -> tx.id to nameResolver(tx) }
                recomputeState()
            }
        }
    }

    fun setSearchQuery(query: String, immediate: Boolean = false) {
        _uiState.update { it.copy(searchQuery = query) }
        debounceJob?.cancel()
        if (immediate || query.isEmpty()) {
            debouncedQuery = query
            recomputeState()
        } else {
            debounceJob = scope.launch {
                delay(debounceMs)
                debouncedQuery = query
                recomputeState()
            }
        }
    }

    fun setTab(tab: HistoryTab) {
        if (_uiState.value.selectedTab != tab) {
            _uiState.update { it.copy(selectedTab = tab) }
            recomputeState()
        }
    }

    fun resetSearch() {
        debounceJob?.cancel()
        debouncedQuery = ""
        _uiState.update { it.copy(searchQuery = "") }
        recomputeState()
    }

    private fun recomputeState() {
        val currentState = _uiState.value
        val zone = zoneProvider()
        val nowMs = nowProvider()
        val query = debouncedQuery

        // 1. All tab filtering & date grouping
        val filteredTransactions = if (query.isBlank()) {
            latestTransactions
        } else {
            latestTransactions.filter { tx ->
                val displayName = resolvedNamesById[tx.id] ?: tx.payeeName
                HistorySearchMatcher.matchesSearch(
                    query = query,
                    displayName = displayName,
                    payeeKey = tx.payeeKey,
                    payeePhone = tx.payeePhone,
                    payeeUpiId = tx.payeeUpiId,
                    amountPaise = tx.amountPaise,
                )
            }
        }

        val sections = HistoryLogic.groupPaymentsByDate(
            transactions = filteredTransactions,
            nowMs = nowMs,
            zone = zone,
        ).map { section ->
            HistoryDateSectionUi(
                label = section.label,
                items = section.items.map { tx ->
                    val amountText = HistoryLogic.formatHistoryAmount(tx.amountPaise)
                    val isUnknown = tx.amountPaise == null || tx.amountPaise <= 0L
                    HistoryPaymentCardUi(
                        id = tx.id,
                        status = tx.status,
                        displayName = resolvedNamesById[tx.id] ?: nameResolver(tx),
                        timeCapsLabel = HistoryLogic.formatTimeCaps(tx.timestamp, zone),
                        amountText = amountText,
                        isAmountUnknown = isUnknown,
                        payeeKey = tx.payeeKey,
                    )
                }
            )
        }

        // 2. People tab aggregation & search filtering
        val txsByKey = latestTransactions.groupBy { it.payeeKey }
        val allPeople = HistoryLogic.buildPeopleRows(latestTransactions) { tx ->
            resolvedNamesById[tx.id] ?: nameResolver(tx)
        }
        val filteredPeople = if (query.isBlank()) {
            allPeople
        } else {
            allPeople.filter { person ->
                val personTxs = txsByKey[person.payeeKey].orEmpty()
                val directMatch = HistorySearchMatcher.matchesSearch(
                    query = query,
                    displayName = person.displayName,
                    payeeKey = person.payeeKey,
                    payeePhone = personTxs.firstOrNull()?.payeePhone,
                    payeeUpiId = personTxs.firstOrNull()?.payeeUpiId,
                    amountPaise = null,
                )
                directMatch || personTxs.any { tx ->
                    HistorySearchMatcher.matchesSearch(
                        query = query,
                        displayName = person.displayName,
                        payeeKey = tx.payeeKey,
                        payeePhone = tx.payeePhone,
                        payeeUpiId = tx.payeeUpiId,
                        amountPaise = tx.amountPaise,
                    )
                }
            }
        }.map { person ->
            HistoryPersonUi(
                payeeKey = person.payeeKey,
                displayName = person.displayName,
                subtitle = person.subtitle,
                paymentCount = person.paymentCount,
                totalSentText = HistoryLogic.formatTotalSentAmount(
                    totalSentPaise = person.totalSentPaise,
                    unknownOnly = person.hasUnknownAmountsOnly,
                ),
                isTotalUnknown = person.hasUnknownAmountsOnly,
            )
        }

        val emptyMessage = when (currentState.selectedTab) {
            HistoryTab.ALL -> when {
                sections.isNotEmpty() -> null
                query.isNotBlank() -> "No payments match '${query.trim()}'"
                else -> "No payments yet. Your first ₹1 payment is the test."
            }
            HistoryTab.PEOPLE -> when {
                filteredPeople.isNotEmpty() -> null
                query.isNotBlank() -> "No people match '${query.trim()}'"
                else -> "No payments yet. Your first ₹1 payment is the test."
            }
        }

        _uiState.update {
            it.copy(
                sections = sections,
                peopleRows = filteredPeople,
                hasAnyTransactions = latestTransactions.isNotEmpty(),
                emptyMessage = emptyMessage,
            )
        }
    }
}
