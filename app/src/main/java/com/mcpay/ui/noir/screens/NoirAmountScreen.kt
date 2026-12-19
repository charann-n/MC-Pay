package com.mcpay.ui.noir.screens

import android.Manifest
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mcpay.McPayApplication
import com.mcpay.data.UserSettings
import com.mcpay.domain.AmountCheck
import com.mcpay.domain.MAX_PAYMENT_RUPEES
import com.mcpay.domain.PayContactMethod
import com.mcpay.domain.PayFunnelReducers
import com.mcpay.domain.PayeeTarget
import com.mcpay.domain.formatCapLabel
import com.mcpay.domain.formatIndianNumber
import com.mcpay.domain.validatePaymentAmount
import com.mcpay.telephony.DialLauncher
import com.mcpay.telephony.DialLauncher.findActivity
import com.mcpay.ui.noir.LetterSquare
import com.mcpay.ui.noir.NoirBg
import com.mcpay.ui.noir.NoirBorder
import com.mcpay.ui.noir.NoirCard
import com.mcpay.ui.noir.NoirChoiceSheet
import com.mcpay.ui.noir.NoirHeader
import com.mcpay.ui.noir.NoirKeypad
import com.mcpay.ui.noir.NoirLavender
import com.mcpay.ui.noir.NoirLavenderEdge
import com.mcpay.ui.noir.NoirMessageSheet
import com.mcpay.ui.noir.NoirMuted
import com.mcpay.ui.noir.NoirShape
import com.mcpay.ui.noir.NoirSheetButtonSpec
import com.mcpay.ui.noir.NoirSheetButtonStyle
import com.mcpay.ui.noir.NoirText
import com.mcpay.ui.noir.NoirTypography
import com.mcpay.ui.noir.PlunkButton
import com.mcpay.ui.noir.SectionLabel
import com.mcpay.util.ContactUtils
import com.mcpay.util.PermissionUtils
import com.mcpay.util.UpiClipboardHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Noir Amount Screen (UI_REDESIGN_SPEC.md §5.4, design/04_amount.jpg).
 */
@Composable
fun NoirAmountScreen(
    payee: PayeeTarget,
    onBack: () -> Unit,
    onPaymentStarted: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as? McPayApplication
    val scope = rememberCoroutineScope()
    var infoSheet by remember { mutableStateOf<Pair<String, String>?>(null) }

    var amountText by rememberSaveable {
        mutableStateOf(payee.prefilledRupees?.takeIf { it > 0 }?.toString() ?: "")
    }
    var showCapLabel by remember { mutableStateOf(false) }
    var capHitNonce by remember { mutableIntStateOf(0) }
    LaunchedEffect(showCapLabel, capHitNonce) {
        if (showCapLabel) {
            delay(2500L)
            showCapLabel = false
        }
    }
    var showConfirmSheet by remember { mutableStateOf(false) }
    var showLegacyCarrierPrompt by remember { mutableStateOf(false) }
    var isCallStarting by remember { mutableStateOf(false) }

    val userSettingsState by (app?.settingsRepository?.settingsFlow
        ?: kotlinx.coroutines.flow.flowOf(UserSettings())).collectAsStateWithLifecycle(initialValue = UserSettings())

    // Lifecycle hooks
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    app?.callStateCoordinator?.ensureListening()
                    app?.volumeController?.restoreIfSavedVolumeExists(windowSeconds = 5)
                }
                Lifecycle.Event.ON_STOP -> {
                    if (app?.paymentSessionManager?.activeRail?.value == com.mcpay.telephony.PaymentRailType.IVR) {
                        app?.paymentSessionManager?.onAppBackgroundedAfterDial()
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val amountRupees = amountText.toLongOrNull() ?: 0L
    val amountCheck = validatePaymentAmount(amountRupees)
    val isValidAmount = amountCheck == AmountCheck.Valid

    val targetPhone = remember(payee) {
        val raw = payee.phone ?: payee.key
        com.mcpay.domain.ContactFunnelLogic.normalizeIndianMobile(raw) ?: raw
    }
    val formattedPhone = remember(targetPhone) {
        ContactUtils.formatPhoneNumber(targetPhone)
    }

    // ── Payment Execution (placeCall: ACTION_CALL if granted, else ask, else ACTION_DIAL) ──
    fun launchDialer(dialUri: String, isIvr: Boolean) {
        DialLauncher.placeCall(
            activity = context.findActivity(),
            code = dialUri,
            fallbackContext = context,
        ) { result ->
            result.fold(
                onSuccess = {
                    onPaymentStarted()
                },
                onFailure = {
                    if (isIvr) {
                        app?.paymentSessionManager?.cancelPaymentSession()
                    } else {
                        app?.paymentSessionManager?.cancelUssdSession()
                    }
                    isCallStarting = false
                    infoSheet = "DIALER UNAVAILABLE" to DialLauncher.NO_DIALER_MESSAGE
                }
            )
        }
    }

    fun executeIvrStart(phone: String, rupees: Long) {
        if (isCallStarting) return
        isCallStarting = true

        scope.launch {
            val starter = app?.paymentStarter
            if (starter == null) {
                isCallStarting = false
                return@launch
            }

            val result = starter.startIvrPayment(
                phone = phone,
                amountRupees = rupees,
                payeeName = payee.name,
                carrier = userSettingsState.carrier
            )

            if (result.isSuccess) {
                launchDialer(result.getOrThrow().dialUri, isIvr = true)
            } else {
                isCallStarting = false
                infoSheet = "CALL FAILED" to "Failed to open dialer: ${result.exceptionOrNull()?.localizedMessage ?: "Unknown error"}"
            }
        }
    }

    fun executeUssdStart(phone: String, rupees: Long) {
        if (isCallStarting) return
        isCallStarting = true

        scope.launch {
            val starter = app?.paymentStarter
            if (starter == null) {
                isCallStarting = false
                return@launch
            }

            val result = starter.startUssdDirectMobilePayment(
                phone = phone,
                amountRupees = rupees,
                payeeName = payee.name,
                carrier = userSettingsState.carrier
            )

            if (result.isSuccess) {
                launchDialer(result.getOrThrow().dialUri, isIvr = false)
            } else {
                isCallStarting = false
                infoSheet = "USSD FAILED" to "Failed to start USSD dialer: ${result.exceptionOrNull()?.localizedMessage ?: "Unknown error"}"
            }
        }
    }

    fun executeUssdUpiIdStart(upiId: String, rupees: Long) {
        if (isCallStarting) return
        isCallStarting = true

        scope.launch {
            val starter = app?.paymentStarter
            if (starter == null) {
                isCallStarting = false
                return@launch
            }

            UpiClipboardHelper.copyUpiId(context, upiId)

            val result = starter.startUssdUpiIdPayment(
                upiId = upiId,
                payeeName = payee.name,
                amountRupees = rupees,
                carrier = userSettingsState.carrier
            )

            if (result.isSuccess) {
                launchDialer(result.getOrThrow().dialUri, isIvr = false)
            } else {
                isCallStarting = false
                infoSheet = "USSD FAILED" to "Failed to start USSD dialer: ${result.exceptionOrNull()?.localizedMessage ?: "Unknown error"}"
            }
        }
    }

    fun handleStartUssd() {
        showConfirmSheet = false
        if (isCallStarting || !isValidAmount) return
        if (payee.isNameStyleUpi && !payee.upiId.isNullOrBlank()) {
            executeUssdUpiIdStart(payee.upiId, amountRupees)
        } else {
            executeUssdStart(targetPhone, amountRupees)
        }
    }

    fun handleStartIvr() {
        showConfirmSheet = false
        if (isCallStarting || !isValidAmount) return
        executeIvrStart(targetPhone, amountRupees)
    }

    // ── Screen Layout ───────────────────────────────────────────────
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NoirBg)
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
                NoirHeader(
                    title = "Amount",
                    onBack = onBack
                )

                Spacer(Modifier.height(16.dp))

                // ── Payee Card (LetterSquare, Name, Number) ──
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(NoirShape)
                        .background(NoirCard)
                        .border(1.dp, NoirBorder, NoirShape)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LetterSquare(letter = payee.displayName)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                text = payee.displayName,
                                style = NoirTypography.bodyName,
                                color = NoirText
                            )
                            val subtitle = if (payee.isNameStyleUpi) {
                                if (!payee.name.isNullOrBlank()) payee.upiId else null
                            } else {
                                if (!payee.name.isNullOrBlank()) formattedPhone else null
                            }
                            if (!subtitle.isNullOrBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = subtitle,
                                    style = NoirTypography.bodySecondary,
                                    color = NoirMuted
                                )
                            }
                        }
                    }
                }

                // Amount Hint (e.g. "The QR asks for ₹250")
                if (payee.prefilledRupees != null && payee.prefilledRupees > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "The QR asks for ₹${payee.prefilledRupees}",
                        style = NoirTypography.bodySecondary.copy(fontSize = 12.sp),
                        color = NoirMuted
                    )
                }

                // Notes (merchant-QR warning in amber, carrier warning)
                if (!payee.merchantWarning.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(NoirShape)
                            .background(NoirCard)
                            .border(1.dp, com.mcpay.ui.noir.NoirStatusPending.copy(alpha = 0.5f), NoirShape)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "⚠ ${payee.merchantWarning}",
                            style = NoirTypography.bodySecondary.copy(
                                fontSize = 12.sp,
                                color = com.mcpay.ui.noir.NoirStatusPending
                            )
                        )
                    }
                }

                if (!payee.carrierWarning.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(NoirShape)
                            .background(NoirCard)
                            .border(1.dp, NoirBorder, NoirShape)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "ℹ ${payee.carrierWarning}",
                            style = NoirTypography.bodySecondary.copy(
                                fontSize = 12.sp,
                                color = NoirMuted
                            )
                        )
                    }
                }

                Spacer(Modifier.height(32.dp))

                // ── Big Serif Amount Display ──
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (amountText.isNotEmpty()) "₹$amountText" else "₹0",
                        style = NoirTypography.bigAmount.copy(
                            fontSize = 56.sp,
                            color = if (amountText.isNotEmpty()) NoirText else NoirMuted.copy(alpha = 0.35f),
                            textAlign = TextAlign.Center
                        )
                    )
                }

                Spacer(Modifier.height(6.dp))
                val capAlpha by animateFloatAsState(
                    targetValue = if (showCapLabel) 1f else 0f,
                    animationSpec = tween(durationMillis = 160),
                    label = "CapLabelFade"
                )
                SectionLabel(
                    text = formatCapLabel(),
                    color = com.mcpay.ui.noir.NoirStatusPending,
                    modifier = Modifier
                        .graphicsLayer { alpha = capAlpha }
                        .then(if (!showCapLabel) Modifier.clearAndSetSemantics {} else Modifier)
                )

                val prefillExceedsCap = (payee.prefilledRupees ?: 0L) > MAX_PAYMENT_RUPEES
                if (amountCheck == AmountCheck.TooLarge || (prefillExceedsCap && amountCheck != AmountCheck.Valid)) {
                    val requestedRupees = payee.prefilledRupees ?: amountRupees
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(NoirShape)
                            .background(NoirCard)
                            .border(1.dp, com.mcpay.ui.noir.NoirStatusPending.copy(alpha = 0.5f), NoirShape)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "This QR asks for ₹${formatIndianNumber(requestedRupees)}, above the ₹${formatIndianNumber(MAX_PAYMENT_RUPEES)} limit. Enter a smaller amount.",
                            style = NoirTypography.bodySecondary.copy(
                                fontSize = 12.sp,
                                color = com.mcpay.ui.noir.NoirStatusPending
                            )
                        )
                    }
                }

                Spacer(Modifier.weight(1f))
                Spacer(Modifier.height(24.dp))

                // ── Keypad (without decimal) ──
                NoirKeypad(
                    onDigit = { digit ->
                        val result = PayFunnelReducers.onAmountDigitChecked(amountText, digit)
                        amountText = result.value
                        if (result.capHit) {
                            showCapLabel = true
                            capHitNonce++
                        } else if (digit.isDigit()) {
                            showCapLabel = false
                        }
                    },
                    onBackspace = {
                        amountText = PayFunnelReducers.onAmountBackspace(amountText)
                        showCapLabel = false
                    },
                    showDecimal = false
                )

                Spacer(Modifier.height(18.dp))

                // ── REVIEW PAYMENT Button ──
                PlunkButton(
                    text = "REVIEW PAYMENT",
                    enabled = isValidAmount && !isCallStarting,
                    onClick = {
                        if (com.mcpay.domain.BankAndCarrierRules.carrierNeedsSelection(userSettingsState.carrier)) {
                            showLegacyCarrierPrompt = true
                        } else {
                            showConfirmSheet = true
                        }
                    }
                )

                Spacer(Modifier.height(12.dp))
            }
        }

    // ── Legacy OTHER Carrier Prompt (once before next payment) ──
    if (showLegacyCarrierPrompt) {
        com.mcpay.ui.noir.NoirLegacyCarrierPromptFlow(
            onCarrierSaved = { chosenCarrier ->
                showLegacyCarrierPrompt = false
                scope.launch {
                    app?.settingsRepository?.updateCarrier(chosenCarrier)
                }
                showConfirmSheet = true
            },
            onDismiss = { showLegacyCarrierPrompt = false }
        )
    }

    // ── Confirm Payment Bottom Sheet ──
    if (showConfirmSheet) {
        NoirConfirmSheet(
            carrier = userSettingsState.carrier,
            bankName = userSettingsState.bank,
            payeeName = payee.name,
            payeePhone = if (payee.isNameStyleUpi) null else targetPhone,
            payeeUpiId = payee.upiId,
            amountRupees = amountRupees,
            onSelectMethod = { method ->
                when (method) {
                    PayContactMethod.USSD -> handleStartUssd()
                    PayContactMethod.IVR -> handleStartIvr()
                }
            },
            onDismiss = { showConfirmSheet = false }
        )
    }

    infoSheet?.let { (title, message) ->
        NoirMessageSheet(
            title = title,
            message = message,
            onDismiss = { infoSheet = null }
        )
    }
}
