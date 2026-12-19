package com.mcpay.ui.noir.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mcpay.data.SettingsRepository
import com.mcpay.domain.DialIntentBuilder
import com.mcpay.domain.IvrDialStringBuilder
import com.mcpay.telephony.DialLauncher
import com.mcpay.ui.noir.DashedDivider
import com.mcpay.ui.noir.GrantAllPermissionsButton
import com.mcpay.ui.noir.NoirBg
import com.mcpay.ui.noir.NoirBorder
import com.mcpay.ui.noir.NoirBorderInput
import com.mcpay.ui.noir.NoirCard
import com.mcpay.ui.noir.NoirCardHigh
import com.mcpay.ui.noir.NoirChoiceSheet
import com.mcpay.ui.noir.NoirHeader
import kotlinx.coroutines.launch
import com.mcpay.ui.noir.NoirLavender
import com.mcpay.ui.noir.NoirLavenderEdge
import com.mcpay.ui.noir.NoirMuted
import com.mcpay.ui.noir.NoirMutedDim
import com.mcpay.ui.noir.NoirShape
import com.mcpay.ui.noir.NoirSheetButtonSpec
import com.mcpay.ui.noir.NoirSheetButtonStyle
import com.mcpay.ui.noir.NoirStatusPending
import com.mcpay.ui.noir.NoirStatusSent
import com.mcpay.ui.noir.NoirText
import com.mcpay.ui.noir.NoirTypography
import com.mcpay.ui.noir.Plunk
import com.mcpay.ui.noir.PlunkButton
import com.mcpay.ui.noir.PlunkSecondaryButton
import com.mcpay.ui.noir.SectionLabel
import com.mcpay.ui.noir.noirTopBarInsets
import com.mcpay.ui.settings.SettingsLogic
import com.mcpay.ui.settings.SettingsPermissionRowState
import com.mcpay.ui.setup.SetupController
import com.mcpay.ui.setup.SetupLogic
import com.mcpay.util.PermissionUtils

/**
 * Noir 5-step Setup Screen (UI_REDESIGN_SPEC.md §5.10, Step U8.3).
 * Uses only com.mcpay.ui.noir tokens & components and preserves all Setup behaviour.
 */
@Composable
fun NoirSetupScreen(
    settingsRepository: SettingsRepository,
    onSetupFinished: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Survive rotation / process death via rememberSaveable
    var savedStep by rememberSaveable { mutableIntStateOf(1) }
    var savedBank by rememberSaveable { mutableStateOf("") }
    var savedCarrier by rememberSaveable { mutableStateOf("") }
    var savedOwnUpiId by rememberSaveable { mutableStateOf("") }

    val controller = remember(settingsRepository) {
        SetupController(
            settingsRepository = settingsRepository,
            scope = scope,
            initialStep = savedStep,
            initialBank = savedBank,
            initialCarrier = savedCarrier,
            initialOwnUpiId = savedOwnUpiId,
        )
    }

    LaunchedEffect(Unit) {
        settingsRepository.settingsFlow.collect { s ->
            controller.updateCustomBanks(s.customBanks)
        }
    }

    val uiState by controller.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(
        uiState.currentStep,
        uiState.selectedBank,
        uiState.selectedCarrier,
        uiState.ownUpiId,
    ) {
        savedStep = uiState.currentStep
        savedBank = uiState.selectedBank
        savedCarrier = uiState.selectedCarrier
        savedOwnUpiId = uiState.ownUpiId
    }

    BackHandler(enabled = uiState.canGoBack) {
        controller.onBack()
    }

    val declaredPermissions = remember(context) {
        PermissionUtils.getDeclaredRuntimePermissions(context)
    }

    fun refreshPermissions() {
        val rows = declaredPermissions.map { item ->
            SettingsLogic.formatPermissionRow(
                permission = item.permission,
                title = item.title,
                deniedConsequence = item.deniedConsequence,
                isGranted = PermissionUtils.isPermissionGranted(context, item.permission),
                isSpecialOverlay = false,
                whyText = item.description,
            )
        } + SettingsLogic.formatPermissionRow(
            permission = PermissionUtils.OVERLAY_PERMISSION.permission,
            title = PermissionUtils.OVERLAY_PERMISSION.title,
            deniedConsequence = PermissionUtils.OVERLAY_PERMISSION.deniedConsequence,
            isGranted = PermissionUtils.canDrawOverlays(context),
            isSpecialOverlay = true,
            whyText = PermissionUtils.OVERLAY_PERMISSION.description,
        )
        controller.updatePermissions(rows)
    }

    LaunchedEffect(declaredPermissions) {
        refreshPermissions()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val requestSinglePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        refreshPermissions()
    }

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
                .padding(horizontal = 20.dp)
        ) {
            // Top bar: 5 progress segments + STEP X OF 5 + NoirHeader title
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .noirTopBarInsets()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = uiState.stepLabel },
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (step in 1..SetupLogic.TOTAL_STEPS) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (step <= uiState.currentStep) NoirLavender else NoirBorder
                                )
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                SectionLabel(
                    text = uiState.stepLabel,
                    color = NoirMuted
                )

                Spacer(Modifier.height(6.dp))

                NoirHeader(
                    title = uiState.stepTitle,
                    onBack = controller::onBack,
                    showBack = uiState.canGoBack,
                    applyTopInsets = false
                )
            }

            // Middle scrollable step content card(s)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (uiState.currentStep) {
                    1 -> SetupStep1WelcomeCard()
                    2 -> SetupStep2BankCarrierCard(
                        bankOptions = uiState.bankOptions,
                        selectedBank = uiState.selectedBank,
                        selectedCarrier = uiState.selectedCarrier,
                        onSelectBank = controller::selectBank,
                        onOpenAddCustomBank = controller::openAddCustomBank,
                        onSelectCarrier = controller::selectCarrier,
                    )
                    3 -> SetupStep3OwnUpiCard(
                        upiId = uiState.ownUpiId,
                        errorMessage = uiState.upiValidationError,
                        canGoNext = uiState.canGoNext,
                        onUpiInputChanged = controller::onUpiInputChanged,
                        onHandleSuggestionClicked = controller::onHandleSuggestionClicked,
                        onSubmit = controller::onNext,
                    )
                    4 -> SetupStep4PermissionsContent(
                        permissions = uiState.permissions,
                        allPermissionsGranted = remember(uiState.permissions) {
                            PermissionUtils.areAllPermissionsGranted(context)
                        },
                        onAllowPermission = { row ->
                            if (row.isSpecialOverlay) {
                                PermissionUtils.openOverlaySettings(context)
                            } else {
                                requestSinglePermissionLauncher.launch(row.permission)
                            }
                        },
                        onOpenAppInfo = {
                            PermissionUtils.openAppDetailsSettings(context)
                        },
                        onRefreshPermissions = ::refreshPermissions
                    )
                    5 -> SetupStep5ActivationCard(
                        onCallHelpline = {
                            val activity = with(DialLauncher) { context.findActivity() }
                            DialLauncher.placeCall(
                                activity = activity,
                                code = DialIntentBuilder.RAW_IVR_HELPLINE,
                                fallbackContext = context,
                            ) { result ->
                                result.onFailure {
                                    android.widget.Toast.makeText(
                                        context,
                                        DialLauncher.NO_DIALER_MESSAGE,
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    )
                }

                Spacer(Modifier.height(8.dp))
            }

            // Pinned bottom navigation buttons (always visible with imePadding)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (uiState.currentStep) {
                    1 -> {
                        PlunkButton(
                            text = "NEXT",
                            enabled = uiState.canGoNext,
                            onClick = controller::onNext
                        )
                    }
                    5 -> {
                        PlunkButton(
                            text = if (uiState.isSaving) "SAVING..." else "FINISH SETUP",
                            enabled = uiState.canGoNext && !uiState.isSaving,
                            onClick = { controller.finishSetup(onSetupFinished) }
                        )
                        PlunkSecondaryButton(
                            text = "BACK",
                            enabled = !uiState.isSaving,
                            onClick = controller::onBack
                        )
                    }
                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PlunkSecondaryButton(
                                text = "BACK",
                                onClick = controller::onBack,
                                modifier = Modifier.weight(0.42f),
                                height = 52.dp
                            )
                            PlunkButton(
                                text = "NEXT",
                                enabled = uiState.canGoNext,
                                onClick = controller::onNext,
                                modifier = Modifier.weight(0.58f),
                                height = 52.dp
                            )
                        }
                    }
                }
            }
        }
    }

    // Step 2 Custom Bank bottom sheet
    if (uiState.showAddCustomBankSheet) {
        com.mcpay.ui.noir.NoirAddCustomBankSheet(
            existingCustomBanks = uiState.customBanks,
            onSave = { normalizedName ->
                controller.onCustomBankAdded(normalizedName)
                scope.launch {
                    settingsRepository.addCustomBank(normalizedName)
                }
            },
            onDismiss = controller::dismissAddCustomBank
        )
    }

    // Step 2 Carrier Warning bottom sheet (§5.10 & §5.12)
    uiState.carrierWarningSheet?.let { (carrier, warning) ->
        NoirChoiceSheet(
            title = "USSD MAY NOT WORK ON ${carrier.uppercase()}",
            message = warning,
            buttons = listOf(
                NoirSheetButtonSpec(
                    text = "OK",
                    style = NoirSheetButtonStyle.PRIMARY_LAVENDER,
                    contentDescription = "OK",
                    onClick = controller::dismissCarrierWarning
                )
            ),
            onDismiss = controller::dismissCarrierWarning
        )
    }
}

@Composable
private fun SetupStepCard(
    modifier: Modifier = Modifier,
    borderColor: androidx.compose.ui.graphics.Color = NoirBorder,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(NoirShape)
            .background(NoirCard)
            .border(1.dp, borderColor, NoirShape)
            .padding(18.dp)
    ) {
        content()
    }
}

@Composable
private fun SetupStep1WelcomeCard() {
    SetupStepCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionLabel(text = "OFFLINE UPI 123PAY")

            Text(
                text = buildAnnotatedString {
                    append("Pay ")
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = NoirLavender)) {
                        append("beyond.")
                    }
                },
                style = NoirTypography.heroLine
            )

            Text(
                text = "Pay any mobile number or UPI QR without internet using official UPI 123Pay voice calls and *99# USSD.",
                style = NoirTypography.bodySecondary.copy(fontSize = 14.sp, lineHeight = 20.sp),
                color = NoirMuted
            )

            DashedDivider()

            SectionLabel(text = "SECURITY PROMISE", color = NoirLavender)
            Text(
                text = "• MC'pay never sees, asks for, or stores your UPI PIN, OTP, or debit card number.\n" +
                    "• You enter your UPI PIN only on your bank's voice call or USSD dial pad.\n" +
                    "• Completely offline — zero internet permission.",
                style = NoirTypography.bodySecondary.copy(fontSize = 13.sp, lineHeight = 20.sp),
                color = NoirText
            )

            DashedDivider()

            SectionLabel(text = "RECOMMENDATION", color = NoirStatusPending)
            Text(
                text = "Start with a small ₹1 payment to experience the flow before sending larger amounts.",
                style = NoirTypography.bodySecondary.copy(fontSize = 13.sp, lineHeight = 19.sp),
                color = NoirMuted
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupStep2BankCarrierCard(
    bankOptions: List<String>,
    selectedBank: String,
    selectedCarrier: String,
    onSelectBank: (String) -> Unit,
    onOpenAddCustomBank: () -> Unit,
    onSelectCarrier: (String) -> Unit,
) {
    SetupStepCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionLabel(text = "BANK")
            Text(
                text = "Choose the bank account linked with UPI 123Pay.",
                style = NoirTypography.bodySecondary.copy(fontSize = 13.sp, lineHeight = 18.sp),
                color = NoirMuted
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                bankOptions.forEach { bank ->
                    SetupToggleChip(
                        label = bank,
                        selected = bank == selectedBank,
                        onClick = { onSelectBank(bank) }
                    )
                }
                SetupToggleChip(
                    label = com.mcpay.domain.BankAndCarrierRules.MY_BANK_ISNT_LISTED,
                    selected = false,
                    onClick = onOpenAddCustomBank
                )
            }

            Spacer(Modifier.height(4.dp))
            DashedDivider()
            Spacer(Modifier.height(4.dp))

            SectionLabel(text = "SIM CARRIER")
            Text(
                text = "Used for carrier-based routing. Make sure this SIM is linked with your bank.",
                style = NoirTypography.bodySecondary.copy(fontSize = 13.sp, lineHeight = 18.sp),
                color = NoirMuted
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsLogic.supportedCarriers.forEach { carrier ->
                    SetupToggleChip(
                        label = carrier,
                        selected = carrier == selectedCarrier,
                        onClick = { onSelectCarrier(carrier) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Plunk(
        faceColor = if (selected) NoirLavender else NoirCardHigh,
        edgeColor = if (selected) NoirLavenderEdge else NoirBorder,
        onClick = onClick
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = NoirTypography.bodyName.copy(
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = if (selected) NoirBg else NoirText
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupStep3OwnUpiCard(
    upiId: String,
    errorMessage: String?,
    canGoNext: Boolean,
    onUpiInputChanged: (String) -> Unit,
    onHandleSuggestionClicked: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    SetupStepCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionLabel(text = "UPI ID FOR MY QR")
            Text(
                text = "Used only on your phone to generate your personal receive QR code.",
                style = NoirTypography.bodySecondary.copy(fontSize = 13.sp, lineHeight = 19.sp),
                color = NoirMuted
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(NoirShape)
                    .background(NoirCardHigh)
                    .border(
                        width = 1.dp,
                        color = if (errorMessage != null) NoirStatusPending else NoirBorderInput,
                        shape = NoirShape
                    )
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (upiId.isEmpty()) {
                    Text(
                        text = "e.g. 9876543210@barodampay",
                        style = NoirTypography.bodyName.copy(fontSize = 15.sp),
                        color = NoirMutedDim
                    )
                }
                BasicTextField(
                    value = upiId,
                    onValueChange = onUpiInputChanged,
                    textStyle = NoirTypography.bodyName.copy(fontSize = 15.sp, color = NoirText),
                    cursorBrush = SolidColor(NoirLavender),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (canGoNext) onSubmit()
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "Own UPI ID input" }
                )
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    style = NoirTypography.bodySecondary.copy(fontSize = 12.sp),
                    color = NoirStatusPending
                )
            }

            DashedDivider()

            SectionLabel(text = "COMMON HANDLES")

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SetupLogic.HANDLE_SUGGESTIONS.forEach { handle ->
                    Plunk(
                        faceColor = NoirCardHigh,
                        edgeColor = NoirBorder,
                        onClick = { onHandleSuggestionClicked(handle) }
                    ) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = handle,
                                style = NoirTypography.bodySecondary.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = NoirLavender
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupStep4PermissionsContent(
    permissions: List<SettingsPermissionRowState>,
    allPermissionsGranted: Boolean,
    onAllowPermission: (SettingsPermissionRowState) -> Unit,
    onOpenAppInfo: () -> Unit,
    onRefreshPermissions: () -> Unit,
) {
    // Android 15 Restricted Settings Card
    SetupStepCard(borderColor = NoirLavenderEdge.copy(alpha = 0.7f)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionLabel(text = "ANDROID 15 RESTRICTED SETTINGS", color = NoirLavender)
            Text(
                text = "Sideloaded apps may need this before overlay permission works: Open App Info → ⋮ menu → Allow restricted settings.",
                style = NoirTypography.bodySecondary.copy(fontSize = 13.sp, lineHeight = 19.sp),
                color = NoirMuted
            )
            PlunkSecondaryButton(
                text = "OPEN APP INFO",
                onClick = onOpenAppInfo,
                height = 48.dp
            )
        }
    }

    // Single card with dashed dividers listing all runtime + overlay permissions
    SetupStepCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            SectionLabel(text = "REQUIRED & OPTIONAL PERMISSIONS")
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Skipping permissions never blocks setup.",
                style = NoirTypography.bodySecondary.copy(fontSize = 12.sp),
                color = NoirMuted
            )
            Spacer(Modifier.height(10.dp))

            permissions.forEachIndexed { index, item ->
                val statusColor = if (item.isGranted) NoirStatusSent else NoirStatusPending
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = NoirTypography.bodyName,
                            color = NoirText
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = item.whyText.ifBlank { item.detailText },
                            style = NoirTypography.bodySecondary.copy(fontSize = 12.sp, lineHeight = 16.sp),
                            color = NoirMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .background(statusColor.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = item.statusLabel,
                                style = NoirTypography.label.copy(
                                    fontSize = 10.sp,
                                    letterSpacing = 1.1.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor
                                )
                            )
                        }
                    }

                    if (!item.isGranted) {
                        Spacer(Modifier.padding(start = 10.dp))
                        Plunk(
                            faceColor = NoirLavender,
                            edgeColor = NoirLavenderEdge,
                            onClick = { onAllowPermission(item) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "ALLOW",
                                    style = NoirTypography.label.copy(
                                        fontSize = 11.sp,
                                        letterSpacing = 1.2.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NoirBg
                                    )
                                )
                            }
                        }
                    }
                }

                if (index < permissions.size - 1) {
                    DashedDivider()
                }
            }
        }
    }

    GrantAllPermissionsButton(
        allGranted = allPermissionsGranted,
        onRefresh = onRefreshPermissions
    )
}

@Composable
private fun SetupStep5ActivationCard(
    onCallHelpline: () -> Unit,
) {
    SetupStepCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionLabel(text = "FIRST-TIME 123PAY SETUP")
            Text(
                text = "If you have never used UPI 123Pay before, tap below to open your dialer for the official helpline once to register your bank account. If already registered, simply tap Finish Setup.",
                style = NoirTypography.bodySecondary.copy(fontSize = 13.5.sp, lineHeight = 20.sp),
                color = NoirMuted
            )

            PlunkSecondaryButton(
                text = "CALL NOW (${IvrDialStringBuilder.IVR_NUMBER})",
                onClick = onCallHelpline,
                height = 52.dp
            )

            Text(
                text = "Opens your phone's dialer (never auto-calls). The voice assistant will guide you.",
                style = NoirTypography.bodySecondary.copy(fontSize = 12.sp, lineHeight = 17.sp),
                color = NoirMutedDim
            )
        }
    }
}
