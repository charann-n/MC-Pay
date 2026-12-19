package com.mcpay.ui.noir.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mcpay.domain.ConfirmSheetStateBuilder
import com.mcpay.domain.PayContactMethod
import com.mcpay.ui.noir.DashedDivider
import com.mcpay.ui.noir.NoirBg
import com.mcpay.ui.noir.NoirLavender
import com.mcpay.ui.noir.NoirLavenderEdge
import com.mcpay.ui.noir.NoirMuted
import com.mcpay.ui.noir.NoirSheet
import com.mcpay.ui.noir.NoirStatusPending
import com.mcpay.ui.noir.NoirText
import com.mcpay.ui.noir.NoirTypography
import com.mcpay.ui.noir.Plunk
import com.mcpay.ui.noir.PlunkSecondaryButton
import com.mcpay.ui.noir.SectionLabel
import com.mcpay.util.AmountUtils
import com.mcpay.util.ContactUtils

/**
 * Noir Confirm Payment bottom sheet (UI_REDESIGN_SPEC.md §5.5, design/05_confirm_sheet.jpg).
 * Supports both phone-number payees (two options) and scanned name-style UPI ID payees (single USSD option).
 */
@Composable
fun NoirConfirmSheet(
    carrier: String,
    bankName: String?,
    payeeName: String?,
    payeePhone: String?,
    amountRupees: Long,
    payeeUpiId: String? = null,
    onSelectMethod: (PayContactMethod) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = remember(carrier, bankName, payeeName, payeePhone, payeeUpiId, amountRupees) {
        ConfirmSheetStateBuilder.buildConfirmSheetState(
            carrier = carrier,
            bankName = bankName,
            payeeName = payeeName,
            payeePhone = payeePhone,
            amountRupees = amountRupees,
            payeeUpiId = payeeUpiId
        )
    }

    val formattedPhone = remember(payeePhone) {
        if (!payeePhone.isNullOrBlank()) ContactUtils.formatPhoneNumber(payeePhone) else null
    }

    val amountPaise = amountRupees * 100L
    val formattedAmount = remember(amountPaise) {
        AmountUtils.formatRupees(amountPaise)
    }

    NoirSheet(
        title = "CONFIRM PAYMENT",
        onDismiss = onDismiss,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ── Paying Section ──
            Column {
                SectionLabel("PAYING")
                Spacer(Modifier.height(4.dp))
                Text(
                    text = state.payeeDisplayName,
                    style = NoirTypography.screenTitle.copy(fontSize = 28.sp),
                    color = NoirText
                )
                if (state.isNameStyleUpi && !state.payeeUpiId.isNullOrBlank() && state.payeeName != null) {
                    Text(
                        text = state.payeeUpiId,
                        style = NoirTypography.bodySecondary,
                        color = NoirMuted
                    )
                } else if (!state.isNameStyleUpi && formattedPhone != null && state.payeeName != null && state.payeeName.isNotBlank()) {
                    Text(
                        text = formattedPhone,
                        style = NoirTypography.bodySecondary,
                        color = NoirMuted
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = formattedAmount,
                    style = NoirTypography.bigAmount.copy(
                        fontSize = 44.sp,
                        color = NoirLavender
                    )
                )
            }

            DashedDivider()

            // ── Pay From Section (Single bank, plain text) ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel("PAY FROM")
                Text(
                    text = state.bankDisplayName,
                    style = NoirTypography.bodyName,
                    color = NoirText
                )
            }

            // ── Dual-SIM Reminder ──
            Text(
                text = state.dualSimReminder,
                style = NoirTypography.bodySecondary.copy(
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                ),
                color = NoirMuted
            )

            Spacer(Modifier.height(4.dp))

            if (state.isNameStyleUpi) {
                // ── Name-Style UPI ID: Single Full-Width USSD Plunk Button ──
                Plunk(
                    modifier = Modifier.fillMaxWidth(),
                    faceColor = NoirLavender,
                    edgeColor = NoirLavenderEdge,
                    enabled = state.ussdOption.enabled,
                    onClick = { onSelectMethod(PayContactMethod.USSD) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .padding(vertical = 10.dp, horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "USSD",
                                style = NoirTypography.bodyName.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                ),
                                color = NoirBg
                            )
                            Text(
                                text = "FASTEST",
                                style = NoirTypography.label.copy(
                                    fontSize = 9.sp,
                                    letterSpacing = 1.2.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = NoirBg
                            )
                        }
                    }
                }

                // 3-Step Muted Note
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "1. Paste the UPI ID   2. Enter the amount   3. Enter your UPI PIN",
                        style = NoirTypography.bodySecondary.copy(fontSize = 11.5.sp),
                        color = NoirMuted
                    )
                    Text(
                        text = "The UPI ID is copied for you",
                        style = NoirTypography.bodySecondary.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = NoirLavender
                    )
                }
            } else {
                // ── Number-Style: Two Plunk Buttons Side-by-Side (USSD & CALL) ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // USSD Button (Lavender Plunk)
                    Plunk(
                        modifier = Modifier.weight(1f),
                        faceColor = NoirLavender,
                        edgeColor = NoirLavenderEdge,
                        enabled = state.ussdOption.enabled,
                        onClick = { onSelectMethod(PayContactMethod.USSD) }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .padding(vertical = 10.dp, horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "USSD",
                                    style = NoirTypography.bodyName.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    ),
                                    color = NoirBg
                                )
                                Text(
                                    text = "FASTEST",
                                    style = NoirTypography.label.copy(
                                        fontSize = 9.sp,
                                        letterSpacing = 1.2.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = NoirBg
                                )
                            }
                        }
                    }

                    // CALL Button (White Plunk)
                    Box(modifier = Modifier.weight(1f)) {
                        PlunkSecondaryButton(
                            text = "CALL",
                            enabled = state.ivrOption.enabled,
                            onClick = { onSelectMethod(PayContactMethod.IVR) },
                            height = 52.dp
                        )
                    }
                }
            }

            // ── Carrier Gating Notice (Under buttons) ──
            if (!state.ussdOption.enabled && !state.ussdOption.reason.isNullOrBlank()) {
                Text(
                    text = state.ussdOption.reason!!,
                    style = NoirTypography.bodySecondary.copy(
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    ),
                    color = NoirStatusPending
                )
            } else if (state.ussdOption.enabled && !state.ussdOption.warning.isNullOrBlank()) {
                Text(
                    text = state.ussdOption.warning!!,
                    style = NoirTypography.bodySecondary.copy(
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    ),
                    color = NoirStatusPending
                )
            }
        }
    }
}
