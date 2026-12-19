package com.mcpay.ui.noir.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mcpay.McPayApplication
import com.mcpay.data.db.TransactionStatus
import com.mcpay.domain.HistoryLogic
import com.mcpay.ui.history.HistoryPaymentCardUi
import com.mcpay.ui.noir.DashedDivider
import com.mcpay.ui.noir.InstrumentSerif
import com.mcpay.ui.noir.LetterSquare
import com.mcpay.ui.noir.NoirBg
import com.mcpay.ui.noir.NoirHeader
import com.mcpay.ui.noir.NoirMuted
import com.mcpay.ui.noir.NoirText
import com.mcpay.ui.noir.NoirTypography
import com.mcpay.ui.noir.PlunkDarkBlock
import com.mcpay.ui.noir.SectionLabel
import com.mcpay.util.ContactUtils
import kotlinx.coroutines.flow.flowOf

/**
 * Noir Person History Screen (UI_REDESIGN_SPEC.md §5.8, Step U6.3b).
 * - NoirHeader with person's name as the title.
 * - Dark hero Plunk block summarizing letter square, name, identifier, count, and total sent.
 * - Payment cards for this payeeKey sorted newest first.
 */
@Composable
fun NoirPersonHistoryScreen(
    payeeKey: String,
    onBack: () -> Unit,
    onPaymentClick: (transactionId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as? McPayApplication
    val repository = app?.transactionRepository

    val transactionsFlow = remember(payeeKey, repository) {
        repository?.getTransactionsByKeyFlow(payeeKey) ?: flowOf(emptyList())
    }
    val transactions by transactionsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    val sortedTxs = remember(transactions) {
        transactions.sortedByDescending { it.timestamp }
    }
    val latestTx = sortedTxs.firstOrNull()

    val displayName = remember(payeeKey, latestTx) {
        ContactUtils.resolveDisplayName(context, payeeKey, latestTx?.payeeName, latestTx?.payeePhone)
    }

    val identifierText = remember(payeeKey, latestTx) {
        HistoryLogic.formatPayeeSubtitle(payeeKey, latestTx?.payeePhone)
    }

    val summary = remember(sortedTxs) {
        val successTxs = sortedTxs.filter { it.status == TransactionStatus.SUCCESS }
        val successWithAmount = successTxs.filter { it.amountPaise != null }
        val totalPaise = successWithAmount.sumOf { it.amountPaise ?: 0L }
        val unknownOnly = successTxs.isNotEmpty() && successWithAmount.isEmpty()
        Pair(
            HistoryLogic.formatTotalSentAmount(totalPaise, unknownOnly),
            unknownOnly
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NoirBg)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        NoirHeader(
            title = displayName,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "person_summary_hero") {
                PlunkDarkBlock(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = null
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LetterSquare(letter = displayName)
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayName,
                                    style = NoirTypography.bodyName,
                                    color = NoirText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (identifierText != displayName) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = identifierText,
                                        style = NoirTypography.bodySecondary,
                                        color = NoirMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        DashedDivider()
                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            val count = sortedTxs.size
                            SectionLabel(
                                text = if (count == 1) "1 PAYMENT" else "$count PAYMENTS",
                                color = NoirMuted
                            )

                            val (totalText, isUnknownTotal) = summary
                            Column(horizontalAlignment = Alignment.End) {
                                SectionLabel(text = "TOTAL SENT", color = NoirMuted)
                                Spacer(Modifier.height(2.dp))
                                if (isUnknownTotal) {
                                    Text(
                                        text = totalText,
                                        style = NoirTypography.bodySecondary,
                                        color = NoirMuted
                                    )
                                } else {
                                    Text(
                                        text = totalText,
                                        style = NoirTypography.bigAmount.copy(
                                            fontFamily = InstrumentSerif,
                                            fontSize = 30.sp,
                                            color = NoirText
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            items(
                items = sortedTxs,
                key = { tx -> "person_tx_${tx.id}" }
            ) { tx ->
                val dateCaps = HistoryLogic.formatHistoryDateHeader(tx.timestamp)
                val timeCaps = HistoryLogic.formatTimeCaps(tx.timestamp)
                val amountText = HistoryLogic.formatHistoryAmount(tx.amountPaise)
                val isUnknown = tx.amountPaise == null || tx.amountPaise <= 0L

                val cardUi = HistoryPaymentCardUi(
                    id = tx.id,
                    status = tx.status,
                    displayName = displayName,
                    timeCapsLabel = timeCaps,
                    amountText = amountText,
                    isAmountUnknown = isUnknown,
                    payeeKey = tx.payeeKey,
                )
                NoirPaymentCard(
                    item = cardUi,
                    subtitleOverride = "$dateCaps · $timeCaps",
                    onClick = { onPaymentClick(tx.id) }
                )
            }
        }
    }
}
