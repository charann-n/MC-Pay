package com.mcpay.ui.noir.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mcpay.McPayApplication
import com.mcpay.R
import com.mcpay.ui.history.PaymentDetailController
import com.mcpay.ui.noir.DashedDivider
import com.mcpay.ui.noir.InstrumentSerif
import com.mcpay.ui.noir.NoirBg
import com.mcpay.ui.noir.NoirBorder
import com.mcpay.ui.noir.NoirBorderInput
import com.mcpay.ui.noir.NoirCard
import com.mcpay.ui.noir.NoirHeader
import com.mcpay.ui.noir.NoirLavender
import com.mcpay.ui.noir.NoirMuted
import com.mcpay.ui.noir.NoirShape
import com.mcpay.ui.noir.NoirText
import com.mcpay.ui.noir.NoirTypography
import com.mcpay.ui.noir.NoirWholeRupeeAmountSheet
import com.mcpay.ui.noir.PlunkButton
import com.mcpay.ui.noir.PlunkDarkBlock
import com.mcpay.ui.noir.PlunkSecondaryButton
import com.mcpay.ui.noir.SectionLabel
import com.mcpay.ui.noir.statusLabelFor

/**
 * Noir Payment Detail Screen (UI_REDESIGN_SPEC.md §5.8, Step U6.3c).
 * - NoirHeader "Payment" with favourite star toggle (outlined vs filled lavender).
 * - Dark Plunk block showing big serif amount + status label (+ USSD confirmed note).
 * - Optional one-time USSD resolve card ("Did this payment go through?") with Yes/No + whole-rupee sheet.
 * - Details card separated by dashed dividers (never shows SMS text or hash).
 * - Full-width "VIEW FULL HISTORY" white Plunk button.
 */
@Composable
fun NoirPaymentDetailScreen(
    transactionId: Long,
    onBack: () -> Unit,
    onViewFullHistory: (payeeKey: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as? McPayApplication
    val repository = app?.transactionRepository
    val scope = rememberCoroutineScope()

    if (repository == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(NoirBg)
                .padding(horizontal = 20.dp)
        ) {
            NoirHeader(title = "Payment", onBack = onBack)
        }
        return
    }

    val controller = remember(transactionId, repository, scope) {
        PaymentDetailController(
            transactionId = transactionId,
            context = context,
            repository = repository,
            sessionManager = app.paymentSessionManager,
            notificationGuide = app.notificationGuide,
            scope = scope,
        )
    }

    val uiState by controller.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NoirBg)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        NoirHeader(
            title = "Payment",
            onBack = onBack,
            trailing = {
                if (uiState.transaction != null) {
                    val isFav = uiState.isFavourite
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(NoirShape)
                            .background(NoirCard)
                            .border(
                                1.dp,
                                if (isFav) NoirLavender.copy(alpha = 0.6f) else NoirBorderInput,
                                NoirShape
                            )
                            .clickable(role = Role.Button) {
                                controller.toggleFavourite()
                            }
                            .semantics {
                                contentDescription = if (isFav) {
                                    "Remove from favourites"
                                } else {
                                    "Add to favourites"
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(
                                id = if (isFav) R.drawable.ic_lucide_star_filled else R.drawable.ic_lucide_star
                            ),
                            contentDescription = null,
                            tint = if (isFav) NoirLavender else NoirMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        )

        val tx = uiState.transaction
        if (!uiState.isLoaded || tx == null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (uiState.isLoaded) {
                    Text(
                        text = "Payment not found",
                        style = NoirTypography.bodySecondary,
                        color = NoirMuted
                    )
                }
            }
            return@Column
        }

        val statusInfo = statusLabelFor(uiState.status)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(10.dp))

            // ── Hero Dark Block (Big Serif Amount + Status Label) ──
            PlunkDarkBlock(
                modifier = Modifier.fillMaxWidth(),
                onClick = null
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (uiState.isAmountUnknown) {
                        Text(
                            text = uiState.amountText,
                            style = NoirTypography.bigAmount.copy(
                                fontFamily = InstrumentSerif,
                                fontSize = 36.sp,
                                color = NoirMuted
                            ),
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Text(
                            text = uiState.amountText,
                            style = NoirTypography.bigAmount.copy(
                                fontFamily = InstrumentSerif,
                                fontSize = 54.sp,
                                color = NoirText
                            ),
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusInfo.color)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = statusInfo.word,
                            style = NoirTypography.label.copy(
                                fontSize = 11.sp,
                                letterSpacing = 1.6.sp,
                                fontWeight = FontWeight.Bold,
                                color = statusInfo.color
                            )
                        )
                    }

                    if (uiState.showUssdConfirmedNote) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Confirmed by you. USSD payments have no bank SMS.",
                            style = NoirTypography.bodySecondary.copy(fontSize = 12.sp),
                            color = NoirMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // ── USSD One-Time Resolve Card ──
            if (uiState.canShowResolveLater) {
                Spacer(Modifier.height(16.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(NoirShape)
                        .background(NoirCard)
                        .border(1.dp, NoirLavender.copy(alpha = 0.45f), NoirShape)
                        .padding(18.dp)
                ) {
                    Text(
                        text = "Did this payment go through?",
                        style = NoirTypography.bodyName.copy(fontSize = 15.sp),
                        color = NoirText
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Confirm whether your USSD payment succeeded or failed.",
                        style = NoirTypography.bodySecondary,
                        color = NoirMuted
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PlunkButton(
                            text = "YES, PAID",
                            onClick = { controller.onResolveYesClicked() },
                            modifier = Modifier.weight(1f),
                            height = 48.dp
                        )
                        PlunkSecondaryButton(
                            text = "NO",
                            onClick = { controller.onResolveNoClicked() },
                            modifier = Modifier.weight(1f),
                            height = 48.dp
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // ── Details Card with Dashed Dividers ──
            val detailRows = buildList {
                add("Recipient" to uiState.recipientName)
                uiState.phoneDisplay?.let { add("Phone number" to it) }
                uiState.upiIdDisplay?.let { add("UPI ID" to it) }
                add("Date" to uiState.dateText)
                add("Time" to uiState.timeText)
                uiState.referenceDisplay?.let { add("Reference" to it) }
                add("Method" to uiState.methodLabel)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(NoirShape)
                    .background(NoirCard)
                    .border(1.dp, NoirBorder, NoirShape)
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                detailRows.forEachIndexed { index, (label, value) ->
                    NoirDetailRow(label = label, value = value)
                    if (index < detailRows.lastIndex) {
                        DashedDivider()
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            PlunkSecondaryButton(
                text = "VIEW FULL HISTORY",
                onClick = { onViewFullHistory(tx.payeeKey) }
            )

            Spacer(Modifier.height(24.dp))
        }
    }

    // ── Whole-Rupee Amount Sheet after "YES, PAID" with Unknown Amount ──
    if (uiState.showAmountSheet) {
        NoirWholeRupeeAmountSheet(
            onSave = { rupees -> controller.onSaveEnteredAmount(rupees) },
            onSkip = { controller.onSkipSheetAmount() },
            onDismiss = { controller.onDismissSheetAmount() }
        )
    }
}

@Composable
private fun NoirDetailRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SectionLabel(
            text = label,
            color = NoirMuted
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = NoirTypography.bodyName,
            color = NoirText,
            textAlign = TextAlign.End
        )
    }
}
