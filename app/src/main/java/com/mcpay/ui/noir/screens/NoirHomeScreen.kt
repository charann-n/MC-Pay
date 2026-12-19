package com.mcpay.ui.noir.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mcpay.McPayApplication
import com.mcpay.R
import com.mcpay.data.SettingsRepository
import com.mcpay.data.UserSettings
import com.mcpay.data.db.Transaction
import com.mcpay.domain.DialerUriBuilder
import com.mcpay.domain.checkBalanceAvailability
import com.mcpay.ui.home.CheckBalanceAction
import com.mcpay.ui.home.HomeController
import com.mcpay.ui.home.RecentCardsBuilder
import com.mcpay.ui.noir.DashedDivider
import com.mcpay.ui.noir.NoirBg
import com.mcpay.ui.noir.NoirBorder
import com.mcpay.ui.noir.NoirCard
import com.mcpay.ui.noir.NoirChoiceSheet
import com.mcpay.ui.noir.NoirCorner
import com.mcpay.ui.noir.NoirLavender
import com.mcpay.ui.noir.NoirMessageSheet
import com.mcpay.ui.noir.NoirMuted
import com.mcpay.ui.noir.NoirShape
import com.mcpay.ui.noir.NoirSheetButtonSpec
import com.mcpay.ui.noir.NoirSheetButtonStyle
import com.mcpay.ui.noir.NoirStatusLabel
import com.mcpay.ui.noir.NoirText
import com.mcpay.ui.noir.NoirTypography
import com.mcpay.ui.noir.NoirWholeRupeeAmountSheet
import com.mcpay.ui.noir.PlunkDarkBlock
import com.mcpay.ui.noir.PlunkHeroBlock
import com.mcpay.ui.noir.PlunkLavenderBlock
import com.mcpay.ui.noir.PlunkTanBlock
import com.mcpay.ui.noir.PlunkWhiteBlock
import com.mcpay.ui.noir.SectionLabel
import com.mcpay.util.ContactUtils
import com.mcpay.util.UpiClipboardHelper

/**
 * Noir Bento Home Screen (UI_REDESIGN_SPEC.md §5.1, design/01_home.jpg).
 */
@Composable
fun NoirHomeScreen(
    settingsRepository: SettingsRepository,
    onScanQrClick: () -> Unit,
    onMyQrClick: () -> Unit,
    onToNumberClick: () -> Unit,
    onToContactClick: () -> Unit,
    onViewAllClick: () -> Unit,
    onPaymentDetailClick: (transactionId: Long) -> Unit,
    onSettingsClick: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val app = context.applicationContext as? McPayApplication
    val repository = app?.transactionRepository

    val recentTransactions by (repository?.getRecentTransactionsFlow(3)
        ?: kotlinx.coroutines.flow.flowOf(emptyList()))
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val settings by settingsRepository.settingsFlow.collectAsStateWithLifecycle(
        initialValue = UserSettings()
    )

    // ── Check Balance (*99*3#) ──────────────────────────────────────
    val checkBalanceStatus = remember(settings.carrier) {
        checkBalanceAvailability(settings.carrier)
    }
    var showBalanceDisabledDialog by remember { mutableStateOf(false) }
    var showBalanceWarningDialog by remember { mutableStateOf(false) }
    var balanceErrorMessage by remember { mutableStateOf<String?>(null) }
    var pendingLegacyCarrierAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun proceedToCheckBalanceCall() {
        val activity = with(com.mcpay.telephony.DialLauncher) { context.findActivity() }
        com.mcpay.telephony.DialLauncher.placeCall(
            activity = activity,
            code = com.mcpay.domain.DialIntentBuilder.RAW_USSD_CHECK_BALANCE,
            fallbackContext = context,
        ) { result ->
            result.onFailure {
                balanceErrorMessage = com.mcpay.telephony.DialLauncher.NO_DIALER_MESSAGE
            }
        }
    }

    fun handleCheckBalanceClick() {
        when (HomeController.determineCheckBalanceAction(checkBalanceStatus)) {
            CheckBalanceAction.SHOW_DISABLED_DIALOG -> showBalanceDisabledDialog = true
            CheckBalanceAction.SHOW_WARNING_DIALOG -> showBalanceWarningDialog = true
            CheckBalanceAction.PROCEED_TO_CALL -> proceedToCheckBalanceCall()
        }
    }

    // ── Active Session Outcome Confirmation (USSD & IVR) ───────────
    val awaitingOutcomeTxId by (app?.paymentSessionManager?.awaitingOutcomeTxId
        ?: kotlinx.coroutines.flow.MutableStateFlow(null)).collectAsStateWithLifecycle()
    val activeRail by (app?.paymentSessionManager?.activeRail
        ?: kotlinx.coroutines.flow.MutableStateFlow(com.mcpay.telephony.PaymentRailType.IVR)).collectAsStateWithLifecycle()
    val sessionState by (app?.paymentSessionManager?.sessionState
        ?: kotlinx.coroutines.flow.MutableStateFlow(com.mcpay.telephony.PaymentSessionState.IDLE)).collectAsStateWithLifecycle()

    var showUssdConfirmDialog by remember { mutableStateOf(false) }
    var showAmountDialog by remember { mutableStateOf(false) }
    var activeUssdTx by remember { mutableStateOf<Transaction?>(null) }
    var enteredRupeesText by remember { mutableStateOf("") }
    var resumeTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(sessionState) {
        if (sessionState == com.mcpay.telephony.PaymentSessionState.CANCELLED) {
            showUssdConfirmDialog = false
            showAmountDialog = false
            activeUssdTx = null
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                resumeTrigger++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(awaitingOutcomeTxId, activeRail, sessionState, recentTransactions, resumeTrigger) {
        if (sessionState == com.mcpay.telephony.PaymentSessionState.CANCELLED) {
            showUssdConfirmDialog = false
            showAmountDialog = false
            activeUssdTx = null
            return@LaunchedEffect
        }

        val tx = awaitingOutcomeTxId?.let { repository?.getTransactionById(it) }
            ?: recentTransactions.firstOrNull()?.takeIf {
                it.status == com.mcpay.data.db.TransactionStatus.PENDING
            }

        if (tx != null && (app?.paymentSessionManager?.shouldTriggerOutcomeSheet(tx) != false)) {
            val elapsed = System.currentTimeMillis() - tx.timestamp
            if (elapsed < com.mcpay.domain.USSD_MIN_RESUME_DELAY_MS) {
                kotlinx.coroutines.delay(com.mcpay.domain.USSD_MIN_RESUME_DELAY_MS - elapsed)
            }
            val freshTx = repository?.getTransactionById(tx.id)
            val freshElapsed = freshTx?.let { (System.currentTimeMillis() - it.timestamp).coerceAtLeast(0L) } ?: 0L
            if (freshTx != null &&
                (app?.paymentSessionManager?.shouldTriggerOutcomeSheet(freshTx) != false) &&
                com.mcpay.domain.UssdOutcomeResolver.canShowDialog(
                    rail = freshTx.rail,
                    currentStatus = freshTx.status,
                    elapsedSinceDialMs = freshElapsed,
                    alreadyPrompted = app?.paymentSessionManager?.isUssdPrompted(freshTx.id) ?: false,
                )
            ) {
                activeUssdTx = freshTx
                enteredRupeesText = freshTx.amountPaise?.let { (it / 100).toString() }
                    ?: freshTx.expectedAmountPaise?.let { (it / 100).toString() }
                    ?: ""
                UpiClipboardHelper.clearIfUpiClip(context)
                showUssdConfirmDialog = true
            }
        }
    }

    // ── Display Cards for Recent Payments ───────────────────────────
    val recentCards = remember(recentTransactions) {
        RecentCardsBuilder.buildRecentCards(
            transactions = recentTransactions,
            nameResolver = { tx ->
                ContactUtils.resolveDisplayName(context, tx.payeeKey, tx.payeeName, tx.payeePhone)
            }
        )
    }

    val bankDisplayName = remember(settings.bank) {
        HomeController.formatBankDisplayName(settings.bank)
    }

    // ── Screen Layout ───────────────────────────────────────────────
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NoirBg)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 18.dp)
        ) {
            // ── 1. Hero Block ──
            PlunkHeroBlock(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp)
                ) {
                    Text(
                        text = "MC PAY",
                        style = NoirTypography.label.copy(
                            fontSize = 12.sp,
                            letterSpacing = 2.6.sp,
                            fontWeight = FontWeight.Bold,
                            color = NoirMuted
                        )
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = buildAnnotatedString {
                            append("Pay ")
                            withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = NoirLavender)) {
                                append("beyond.")
                            }
                        },
                        style = NoirTypography.heroLine
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = bankDisplayName,
                        style = NoirTypography.label.copy(
                            fontSize = 11.sp,
                            letterSpacing = 2.0.sp,
                            color = NoirMuted
                        )
                    )

                    Spacer(Modifier.height(26.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Underlined CHECK BALANCE link
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clickable(
                                    role = Role.Button,
                                    onClick = { handleCheckBalanceClick() }
                                )
                                .semantics { contentDescription = "Check balance" },
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = "CHECK BALANCE",
                                style = NoirTypography.label.copy(
                                    color = NoirLavender,
                                    fontSize = 10.5.sp,
                                    letterSpacing = 2.2.sp,
                                    textDecoration = TextDecoration.Underline,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }

                        // Lavender settings gear icon
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable(
                                    role = Role.Button,
                                    onClick = onSettingsClick
                                )
                                .semantics { contentDescription = "Settings" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_lucide_settings),
                                contentDescription = null,
                                tint = NoirLavender,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // ── 2. Bento Grid ──
            // Rows 1 & 2: Scan QR (Left 2x2) + My QR & To Number (Right 2x1 each)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Scan QR (2 cols x 2 rows: 200dp tall)
                PlunkWhiteBlock(
                    modifier = Modifier
                        .weight(1f)
                        .height(200.dp)
                        .semantics { contentDescription = "Scan QR and pay" },
                    onClick = {
                        if (com.mcpay.domain.BankAndCarrierRules.carrierNeedsSelection(settings.carrier)) {
                            pendingLegacyCarrierAction = onScanQrClick
                        } else {
                            onScanQrClick()
                        }
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Scan frame icon (corner brackets with scan line)
                        Box(
                            modifier = Modifier.size(56.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 2.5f.dp.toPx()
                                val corner = 16.dp.toPx()
                                val w = size.width
                                val h = size.height
                                val cornerColor = NoirBg

                                // Top-left
                                drawLine(cornerColor, Offset(0f, corner), Offset(0f, 0f), stroke, StrokeCap.Round)
                                drawLine(cornerColor, Offset(0f, 0f), Offset(corner, 0f), stroke, StrokeCap.Round)
                                // Top-right
                                drawLine(cornerColor, Offset(w - corner, 0f), Offset(w, 0f), stroke, StrokeCap.Round)
                                drawLine(cornerColor, Offset(w, 0f), Offset(w, corner), stroke, StrokeCap.Round)
                                // Bottom-left
                                drawLine(cornerColor, Offset(0f, h - corner), Offset(0f, h), stroke, StrokeCap.Round)
                                drawLine(cornerColor, Offset(0f, h), Offset(corner, h), stroke, StrokeCap.Round)
                                // Bottom-right
                                drawLine(cornerColor, Offset(w - corner, h), Offset(w, h), stroke, StrokeCap.Round)
                                drawLine(cornerColor, Offset(w, h), Offset(w, h - corner), stroke, StrokeCap.Round)
                            }

                            Icon(
                                painter = painterResource(id = R.drawable.ic_lucide_scan_line),
                                contentDescription = null,
                                tint = NoirBg,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        Column {
                            Text(
                                text = "Scan\nQR",
                                style = NoirTypography.screenTitle.copy(
                                    fontSize = 50.sp,
                                    lineHeight = 44.sp,
                                    color = NoirBg
                                )
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "PAY IN ONE TAP",
                                style = NoirTypography.label.copy(
                                    fontSize = 10.5.sp,
                                    letterSpacing = 2.2.sp,
                                    color = Color(0xFF6E6E76)
                                )
                            )
                        }
                    }
                }

                // Right Column: My QR (top) + To Number (bottom)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // My QR (2 cols x 1 row: 92dp tall)
                    PlunkLavenderBlock(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                            .semantics { contentDescription = "My QR" },
                        onClick = onMyQrClick
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_lucide_qr_code),
                                contentDescription = null,
                                tint = NoirBg,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = "MY QR",
                                style = NoirTypography.label.copy(
                                    fontSize = 12.5.sp,
                                    letterSpacing = 2.0.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NoirBg
                                )
                            )
                        }
                    }

                    // To Number (2 cols x 1 row: 92dp tall)
                    PlunkTanBlock(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                            .semantics { contentDescription = "Pay to number" },
                        onClick = onToNumberClick
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_lucide_hash),
                                contentDescription = null,
                                tint = NoirBg,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = "TO NUMBER",
                                style = NoirTypography.label.copy(
                                    fontSize = 12.5.sp,
                                    letterSpacing = 2.0.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NoirBg
                                )
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Row 3: To Contact (4 cols x 1 row: full width, 92dp tall)
            PlunkDarkBlock(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .semantics { contentDescription = "Pay to contact" },
                onClick = onToContactClick
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_lucide_users),
                            contentDescription = null,
                            tint = com.mcpay.ui.noir.NoirContactsGreen,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "To contact",
                                style = NoirTypography.screenTitle.copy(
                                    fontSize = 32.sp,
                                    color = NoirText
                                )
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "RECENT PEOPLE ON TOP",
                                style = NoirTypography.label.copy(
                                    fontSize = 10.5.sp,
                                    letterSpacing = 2.0.sp,
                                    color = NoirMuted
                                )
                            )
                        }
                    }

                    Icon(
                        painter = painterResource(id = R.drawable.ic_lucide_arrow_up_right),
                        contentDescription = null,
                        tint = com.mcpay.ui.noir.NoirContactsGreen,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            // ── 3. Recent Payments Strip ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel(
                    text = "LAST 3 PAYMENTS · SWIPE",
                    color = NoirMuted
                )

                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clickable(
                            role = Role.Button,
                            onClick = onViewAllClick
                        )
                        .semantics { contentDescription = "View all payments" },
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Text(
                        text = "VIEW ALL ›",
                        style = NoirTypography.label.copy(
                            fontSize = 11.sp,
                            letterSpacing = 1.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = NoirLavender
                        )
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            if (recentCards.isEmpty()) {
                // Empty state card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(NoirShape)
                        .background(NoirCard)
                        .border(1.dp, NoirBorder, NoirShape)
                        .padding(vertical = 24.dp, horizontal = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No payments yet. Your first ₹1 payment is the test.",
                        style = NoirTypography.bodySecondary.copy(fontSize = 14.sp),
                        color = NoirMuted,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                // Horizontal scrolling cards strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    recentCards.forEach { card ->
                        Box(
                            modifier = Modifier
                                .width(160.dp)
                                .clip(NoirShape)
                                .background(NoirCard)
                                .border(1.dp, NoirBorder, NoirShape)
                                .clickable { onPaymentDetailClick(card.id) }
                                .padding(14.dp)
                        ) {
                            Column {
                                NoirStatusLabel(status = card.status)

                                Spacer(Modifier.height(10.dp))

                                if (card.isAmountUnknown) {
                                    Text(
                                        text = "Amount unknown",
                                        style = NoirTypography.bodySecondary.copy(
                                            fontSize = 13.sp,
                                            color = NoirMuted
                                        )
                                    )
                                } else {
                                    Text(
                                        text = card.amountText,
                                        style = NoirTypography.screenTitle.copy(
                                            fontSize = 32.sp,
                                            color = NoirText
                                        )
                                    )
                                }

                                Spacer(Modifier.height(10.dp))
                                DashedDivider()
                                Spacer(Modifier.height(10.dp))

                                Text(
                                    text = card.displayName,
                                    style = NoirTypography.bodyName,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Spacer(Modifier.height(4.dp))

                                Text(
                                    text = card.dateTimeLabel,
                                    style = NoirTypography.label.copy(
                                        fontSize = 11.sp,
                                        letterSpacing = 0.5.sp,
                                        color = Color(0xFF6E6E76)
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
        }
    }

    // ── Noir Bottom Sheets ──────────────────────────────────────────
    if (showUssdConfirmDialog && activeUssdTx != null) {
        val tx = activeUssdTx!!
        val payeeDisplay = ContactUtils.resolveDisplayName(context, tx.payeeKey, tx.payeeName, tx.payeePhone)
        val sheetModel = HomeController.buildUssdOutcomeSheetState(
            rail = tx.rail,
            amountPaise = tx.amountPaise,
            expectedAmountPaise = tx.expectedAmountPaise,
            payeeDisplay = payeeDisplay
        )

        NoirChoiceSheet(
            title = sheetModel.title,
            message = "${sheetModel.promptText}\n${sheetModel.subtitleText}",
            headerContent = {
                Column {
                    Text(
                        text = sheetModel.payeeDisplay,
                        style = NoirTypography.screenTitle.copy(fontSize = 26.sp),
                        color = NoirText
                    )
                    if (sheetModel.formattedAmount != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = sheetModel.formattedAmount,
                            style = NoirTypography.bigAmount.copy(
                                fontSize = 44.sp,
                                color = NoirText
                            )
                        )
                    }
                }
            },
            buttons = listOf(
                NoirSheetButtonSpec(
                    text = sheetModel.yesButtonText,
                    style = NoirSheetButtonStyle.PRIMARY_LAVENDER,
                    contentDescription = sheetModel.yesButtonText,
                    onClick = {
                        showUssdConfirmDialog = false
                        val rememberedAmount = tx.amountPaise ?: tx.expectedAmountPaise
                        if (!sheetModel.requiresAmountFollowUp && rememberedAmount != null && rememberedAmount > 0L) {
                            app?.paymentSessionManager?.confirmUssdSuccess(tx.id, rememberedAmount)
                        } else {
                            showAmountDialog = true
                        }
                    }
                ),
                NoirSheetButtonSpec(
                    text = sheetModel.noButtonText,
                    style = NoirSheetButtonStyle.SECONDARY_WHITE,
                    contentDescription = sheetModel.noButtonText,
                    onClick = {
                        showUssdConfirmDialog = false
                        app?.paymentSessionManager?.confirmUssdFailure(tx.id)
                    }
                ),
                NoirSheetButtonSpec(
                    text = sheetModel.notSureButtonText,
                    style = NoirSheetButtonStyle.CARD_DARK,
                    contentDescription = sheetModel.notSureButtonText,
                    onClick = {
                        showUssdConfirmDialog = false
                        if (!sheetModel.isIvr) {
                            app?.paymentSessionManager?.confirmUssdUnknown(tx.id)
                        }
                    }
                ),
            ),
            onDismiss = {
                showUssdConfirmDialog = false
                if (!sheetModel.isIvr) {
                    app?.paymentSessionManager?.confirmUssdUnknown(tx.id)
                }
            }
        )
    }

    if (showAmountDialog && activeUssdTx != null) {
        val tx = activeUssdTx!!
        NoirWholeRupeeAmountSheet(
            initialAmountRupees = enteredRupeesText,
            onSave = { rupees ->
                showAmountDialog = false
                app?.paymentSessionManager?.confirmUssdSuccess(tx.id, rupees * 100L)
            },
            onSkip = {
                showAmountDialog = false
                app?.paymentSessionManager?.confirmUssdSuccess(tx.id, tx.amountPaise)
            },
            onDismiss = {
                showAmountDialog = false
                app?.paymentSessionManager?.confirmUssdSuccess(tx.id, tx.amountPaise)
            }
        )
    }

    pendingLegacyCarrierAction?.let { nextAction ->
        com.mcpay.ui.noir.NoirLegacyCarrierPromptFlow(
            onCarrierSaved = { chosenCarrier ->
                pendingLegacyCarrierAction = null
                scope.launch {
                    settingsRepository.updateCarrier(chosenCarrier)
                }
                nextAction()
            },
            onDismiss = { pendingLegacyCarrierAction = null }
        )
    }

    if (showBalanceDisabledDialog) {
        val reason = checkBalanceStatus.reason ?: "${settings.carrier} reportedly doesn't support USSD (*99#)."
        NoirMessageSheet(
            title = "CHECK BALANCE",
            message = reason,
            onDismiss = { showBalanceDisabledDialog = false }
        )
    }

    if (showBalanceWarningDialog) {
        val warning = checkBalanceStatus.warning ?: "MC'pay's USSD hasn't been tested on your carrier. Check balance may not work."
        NoirChoiceSheet(
            title = "CHECK BALANCE",
            message = warning,
            buttons = listOf(
                NoirSheetButtonSpec(
                    text = "CONTINUE",
                    style = NoirSheetButtonStyle.PRIMARY_LAVENDER,
                    contentDescription = "Continue",
                    onClick = {
                        showBalanceWarningDialog = false
                        proceedToCheckBalanceCall()
                    }
                ),
                NoirSheetButtonSpec(
                    text = "CANCEL",
                    style = NoirSheetButtonStyle.SECONDARY_WHITE,
                    contentDescription = "Cancel",
                    onClick = { showBalanceWarningDialog = false }
                )
            ),
            onDismiss = { showBalanceWarningDialog = false }
        )
    }

    if (balanceErrorMessage != null) {
        NoirMessageSheet(
            title = "CHECK BALANCE",
            message = balanceErrorMessage ?: "",
            onDismiss = { balanceErrorMessage = null }
        )
    }
}
