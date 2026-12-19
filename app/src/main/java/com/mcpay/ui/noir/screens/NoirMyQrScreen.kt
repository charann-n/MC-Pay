package com.mcpay.ui.noir.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mcpay.data.SettingsRepository
import com.mcpay.domain.UpiClipboardPolicy
import com.mcpay.ui.myqr.MyQrController
import com.mcpay.ui.noir.NoirBg
import com.mcpay.ui.noir.NoirBorder
import com.mcpay.ui.noir.NoirCard
import com.mcpay.ui.noir.NoirCorner
import com.mcpay.ui.noir.NoirHeader
import com.mcpay.ui.noir.NoirKeypad
import com.mcpay.ui.noir.NoirLavender
import com.mcpay.ui.noir.NoirLavenderEdge
import com.mcpay.ui.noir.NoirMuted
import com.mcpay.ui.noir.NoirShape
import com.mcpay.ui.noir.NoirSheet
import com.mcpay.ui.noir.NoirText
import com.mcpay.ui.noir.NoirToggle
import com.mcpay.ui.noir.NoirTypography
import com.mcpay.ui.noir.NoirWhiteFace
import com.mcpay.ui.noir.Plunk
import com.mcpay.ui.noir.PlunkButton
import com.mcpay.ui.noir.PlunkSecondaryButton
import com.mcpay.util.AmountUtils
import com.mcpay.util.UpiClipboardHelper
import kotlinx.coroutines.delay

/**
 * Noir My QR Screen (UI_REDESIGN_SPEC.md §5.7, design/07_my_qr.jpg).
 * - Displays centered local ZXing QR inside a white Plunk block with #5A44C9 lavender shadow.
 * - Shows saved UPI ID below QR (and "+91 XXXXX XXXXX" only if UPI ID starts with 10 digits). No name.
 * - Supports temporary Fixed Amount via NoirToggle + NoirSheet (with decimal keypad).
 * - Single bottom COPY UPI ID secondary Plunk button.
 */
@Composable
fun NoirMyQrScreen(
    settingsRepository: SettingsRepository,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val controller = remember(settingsRepository, scope) {
        MyQrController(settingsRepository = settingsRepository, scope = scope)
    }
    val uiState by controller.uiState.collectAsStateWithLifecycle()

    DisposableEffect(controller) {
        onDispose {
            controller.resetTemporaryAmount()
        }
    }

    val context = LocalContext.current
    var isCopied by remember { mutableStateOf(false) }
    var clearNonce by remember { mutableStateOf(0) }

    LaunchedEffect(isCopied) {
        if (isCopied) {
            delay(2000L)
            isCopied = false
        }
    }

    LaunchedEffect(clearNonce) {
        if (clearNonce > 0) {
            delay(UpiClipboardPolicy.MY_QR_CLEAR_DELAY_MS)
            UpiClipboardHelper.clearIfUpiClip(context)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NoirBg)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        NoirHeader(
            title = "My QR",
            onBack = onBack
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = maxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!uiState.isLoaded) {
                    // Neutral placeholder while initial settings flow emits (avoids flicker)
                    Box(
                        modifier = Modifier
                            .size(248.dp)
                            .clip(NoirShape)
                            .background(NoirCard)
                    )
                } else if (!uiState.hasValidUpiId) {
                    // Empty state when no valid UPI ID is saved
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(NoirShape)
                            .background(NoirCard)
                            .border(1.dp, NoirBorder, NoirShape)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Add your UPI ID in Settings to see your QR",
                            style = NoirTypography.bodyName.copy(fontSize = 15.sp),
                            color = NoirText,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(20.dp))

                        PlunkButton(
                            text = "OPEN SETTINGS",
                            onClick = onOpenSettings
                        )
                    }
                } else {
                    // White Plunk block holding centered QR, optional Amount line, UPI ID, and phone line
                    Plunk(
                        modifier = Modifier.fillMaxWidth(),
                        faceColor = NoirWhiteFace,
                        edgeColor = NoirLavenderEdge,
                        shadowOffset = 5.dp,
                        cornerRadius = NoirCorner,
                        onClick = null
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Centered QR square (248dp, black on white, 4-module quiet zone from ZXing)
                            Box(
                                modifier = Modifier
                                    .size(248.dp)
                                    .semantics { contentDescription = "QR code for your UPI ID" },
                                contentAlignment = Alignment.Center
                            ) {
                                val bitmap = uiState.qrBitmap
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Fit
                                    )
                                } else {
                                    // Neutral placeholder square while generating initial QR (no spinner flicker)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(NoirShape)
                                            .background(Color(0xFFF2F2F5))
                                    )
                                }
                            }

                            // Lavender-tinted amount line above UPI ID when Fixed Amount is ON
                            val activeAmountPaise = uiState.customAmountPaise
                            if (activeAmountPaise != null) {
                                Spacer(Modifier.height(12.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(NoirShape)
                                        .background(NoirLavender.copy(alpha = 0.24f))
                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "Amount: ${AmountUtils.formatRupees(activeAmountPaise)}",
                                        style = NoirTypography.bodyName,
                                        color = NoirLavenderEdge,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            Spacer(Modifier.height(if (activeAmountPaise != null) 10.dp else 14.dp))

                            // Saved UPI ID (small, Sora, dark grey — NO name)
                            Text(
                                text = uiState.upiId,
                                style = NoirTypography.bodySecondary.copy(
                                    fontSize = 13.sp,
                                    color = Color(0xFF4A4A52)
                                ),
                                textAlign = TextAlign.Center
                            )

                            // Phone number line ONLY when UPI ID starts with a 10-digit number
                            val phoneLine = uiState.formattedPhone
                            if (phoneLine != null) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = phoneLine,
                                    style = NoirTypography.bodySecondary.copy(
                                        fontSize = 12.sp,
                                        color = Color(0xFF6E6E76)
                                    ),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    // "Fixed amount" toggle card below
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(NoirShape)
                            .background(NoirCard)
                            .border(1.dp, NoirBorder, NoirShape)
                            .padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Text(
                                text = "Fixed amount",
                                style = NoirTypography.bodyName,
                                color = NoirText
                            )
                            Spacer(Modifier.height(2.dp))
                            val activeAmountPaise = uiState.customAmountPaise
                            val subLine = if (activeAmountPaise != null) {
                                "Payer can't change it · ${AmountUtils.formatRupees(activeAmountPaise)}"
                            } else {
                                "Payer can't change it"
                            }
                            Text(
                                text = subLine,
                                style = NoirTypography.bodySecondary,
                                color = NoirMuted
                            )
                        }

                        NoirToggle(
                            checked = uiState.isFixedAmountOn,
                            onCheckedChange = { checked ->
                                controller.onFixedAmountToggleChanged(checked)
                            },
                            contentDescriptionText = "Fixed amount switch"
                        )
                    }
                }
            }
        }

        // Bottom full-width white secondary Plunk button (only when a valid UPI ID is saved)
        if (uiState.hasValidUpiId) {
            Spacer(Modifier.height(12.dp))
            PlunkSecondaryButton(
                text = if (isCopied) "COPIED" else "COPY UPI ID",
                modifier = Modifier.semantics { contentDescription = "Copy UPI ID" },
                onClick = {
                    val text = controller.copyUpiId()
                    if (text != null) {
                        UpiClipboardHelper.copyUpiId(context, text)
                        isCopied = true
                        clearNonce++
                    }
                }
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    // Fixed Amount Entry Sheet
    if (uiState.showAmountSheet) {
        NoirSheet(
            title = "FIXED AMOUNT",
            onDismiss = { controller.onDismissAmountSheet() }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val typed = uiState.sheetTypedAmount
                Text(
                    text = if (typed.isNotEmpty()) "₹$typed" else "₹0",
                    style = NoirTypography.bigAmount.copy(
                        fontSize = 52.sp,
                        color = if (typed.isNotEmpty()) NoirText else NoirMuted.copy(alpha = 0.35f),
                        textAlign = TextAlign.Center
                    )
                )

                Spacer(Modifier.height(18.dp))

                NoirKeypad(
                    onDigit = { digit -> controller.onKeypadKey(digit) },
                    onBackspace = { controller.onKeypadKey('<') },
                    showDecimal = true,
                    onDecimal = { controller.onKeypadKey('.') }
                )

                Spacer(Modifier.height(18.dp))

                PlunkButton(
                    text = "SHOW QR",
                    enabled = uiState.canShowSheetQr,
                    onClick = { controller.onShowQr() }
                )
            }
        }
    }
}
