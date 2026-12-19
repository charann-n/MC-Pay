package com.mcpay.ui.noir.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mcpay.McPayApplication
import com.mcpay.R
import com.mcpay.data.SettingsRepository
import com.mcpay.domain.DialIntentBuilder
import com.mcpay.telephony.DialLauncher
import com.mcpay.ui.noir.DashedDivider
import com.mcpay.ui.noir.GrantAllPermissionsButton
import com.mcpay.ui.noir.LetterSquare
import com.mcpay.ui.noir.NoirBg
import com.mcpay.ui.noir.NoirBorder
import com.mcpay.ui.noir.NoirBorderInput
import com.mcpay.ui.noir.NoirCard
import com.mcpay.ui.noir.NoirCardHigh
import com.mcpay.ui.noir.NoirChoiceSheet
import com.mcpay.ui.noir.NoirHeader
import com.mcpay.ui.noir.NoirLavender
import com.mcpay.ui.noir.NoirLavenderEdge
import com.mcpay.ui.noir.NoirMessageSheet
import com.mcpay.ui.noir.NoirMuted
import com.mcpay.ui.noir.NoirMutedDim
import com.mcpay.ui.noir.NoirShape
import com.mcpay.ui.noir.NoirSheet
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
import com.mcpay.ui.settings.SettingsController
import com.mcpay.ui.settings.SettingsLogic
import com.mcpay.ui.settings.SettingsPermissionRowState
import com.mcpay.ui.settings.SettingsSheet
import com.mcpay.util.PermissionUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

private val NoirCoralDanger = Color(0xFFFF6B6B)

/**
 * Noir Settings Screen (UI_REDESIGN_SPEC.md §5.9, design/09_settings.jpg).
 * Keeps existing MC'pay Settings behaviour and Change Bank popup with zero mock items.
 */
@Composable
fun NoirSettingsScreen(
    settingsRepository: SettingsRepository,
    onBack: () -> Unit,
    onAboutClick: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val appVersionName = remember(context) {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        } catch (_: Exception) {
            null
        }
    }

    val controller = remember(settingsRepository, appVersionName) {
        SettingsController(
            settingsRepository = settingsRepository,
            scope = scope,
            appVersionName = appVersionName,
        )
    }

    val uiState by controller.uiState.collectAsStateWithLifecycle()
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
            )
        } + SettingsLogic.formatPermissionRow(
            permission = PermissionUtils.OVERLAY_PERMISSION.permission,
            title = PermissionUtils.OVERLAY_PERMISSION.title,
            deniedConsequence = PermissionUtils.OVERLAY_PERMISSION.deniedConsequence,
            isGranted = PermissionUtils.canDrawOverlays(context),
            isSpecialOverlay = true,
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            NoirHeader(
                title = "Settings",
                onBack = onBack
            )

            Spacer(Modifier.height(10.dp))

            // ── 1. Profile Card (§5.9 & design/09_settings.jpg) ──
            NoirGroupedCard(
                modifier = Modifier
                    .clickable(role = Role.Button, onClick = controller::openEditOwnUpi)
                    .semantics { contentDescription = "Edit own UPI ID" }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.profileCard.title,
                            style = NoirTypography.bodyName.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (uiState.profileCard.isUpiSet) NoirText else NoirLavender,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = uiState.profileCard.subtitle,
                            style = NoirTypography.bodySecondary.copy(fontSize = 13.sp),
                            color = NoirMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    LetterSquare(
                        letter = uiState.profileCard.avatarLetter,
                        size = 44.dp,
                        textColor = NoirLavender
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // ── 2. Account Card ──
            SectionLabel(text = "ACCOUNT")
            Spacer(Modifier.height(8.dp))

            NoirGroupedCard {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsAccountRow(
                        title = "Linked bank",
                        value = uiState.settings.bank,
                        onClick = controller::openChangeBank
                    )

                    DashedDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    SettingsAccountRow(
                        title = "SIM carrier",
                        value = uiState.carrierDisplay,
                        warningText = uiState.carrierWarningText,
                        onClick = controller::openCarrierPicker
                    )

                    DashedDivider(modifier = Modifier.padding(horizontal = 16.dp))

                    SettingsAccountRow(
                        title = "Own UPI ID",
                        value = uiState.settings.ownUpiId.ifBlank { "Not set" },
                        valueMuted = uiState.settings.ownUpiId.isBlank(),
                        onClick = controller::openEditOwnUpi
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // ── 3. Permissions Card ──
            SectionLabel(text = "PERMISSIONS")
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Tap any permission that is not granted to enable it.",
                style = NoirTypography.bodySecondary.copy(fontSize = 12.sp),
                color = NoirMuted
            )
            Spacer(Modifier.height(8.dp))

            NoirGroupedCard {
                Column(modifier = Modifier.fillMaxWidth()) {
                    uiState.permissions.forEachIndexed { index, item ->
                        SettingsPermissionRow(
                            item = item,
                            onClick = {
                                if (!item.isGranted) {
                                    if (item.isSpecialOverlay) {
                                        PermissionUtils.openOverlaySettings(context)
                                    } else {
                                        requestSinglePermissionLauncher.launch(item.permission)
                                    }
                                }
                            }
                        )
                        if (index < uiState.permissions.size - 1) {
                            DashedDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Android 15 Restricted settings shortcut
            NoirGroupedCard(
                modifier = Modifier
                    .clickable(role = Role.Button) {
                        PermissionUtils.openAppDetailsSettings(context)
                    }
                    .semantics { contentDescription = "Open App Info and restricted settings" }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "App info & restricted settings",
                            style = NoirTypography.bodyName,
                            color = NoirText
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Android 15 shortcut if permissions are blocked",
                            style = NoirTypography.bodySecondary.copy(fontSize = 12.sp),
                            color = NoirMuted
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    ChevronRightIcon()
                }
            }

            Spacer(Modifier.height(12.dp))

            GrantAllPermissionsButton(
                allGranted = remember(uiState.permissions) {
                    PermissionUtils.areAllPermissionsGranted(context)
                },
                onRefresh = ::refreshPermissions
            )

            Spacer(Modifier.height(22.dp))

            // ── 4. About Card ──
            SectionLabel(text = "ABOUT")
            Spacer(Modifier.height(8.dp))

            NoirGroupedCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "App version",
                        style = NoirTypography.bodyName,
                        color = NoirText
                    )
                    Text(
                        text = uiState.appVersionDisplay,
                        style = NoirTypography.bodySecondary.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = NoirMuted
                    )
                }
                DashedDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(role = Role.Button, onClick = onAboutClick)
                        .semantics { contentDescription = "About and licences" }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "About and licences",
                        style = NoirTypography.bodyName,
                        color = NoirText
                    )
                    ChevronRightIcon()
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }

    // ── Bottom Sheets (§5.12) ───────────────────────────────────────
    when (val sheet = uiState.activeSheet) {
        SettingsSheet.None -> Unit

        SettingsSheet.ChangeBankInstructions -> {
            ChangeBankInstructionsSheet(
                onDialUssd = {
                    val activity = with(DialLauncher) { context.findActivity() }
                    DialLauncher.placeCall(
                        activity = activity,
                        code = DialIntentBuilder.RAW_USSD_DEREGISTER,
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
                },
                onCallIvr = {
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
                },
                onProceedToBankPicker = controller::proceedToBankPicker,
                onDismiss = controller::dismissSheet
            )
        }

        is SettingsSheet.BankPicker -> {
            com.mcpay.ui.noir.NoirChipPickerSheet(
                title = "SELECT NEW BANK",
                subtitle = "Choose your newly registered bank account:",
                options = uiState.bankOptions,
                selectedOption = sheet.selectedBank,
                primaryButtonText = "SAVE BANK",
                secondaryButtonText = "BACK",
                extraActionLabel = com.mcpay.domain.BankAndCarrierRules.MY_BANK_ISNT_LISTED,
                onExtraActionClick = controller::openAddCustomBank,
                onSelect = controller::selectBank,
                onPrimaryClick = controller::saveSelectedBank,
                onSecondaryClick = controller::backToChangeBankInstructions,
                onDismiss = controller::dismissSheet
            )
        }

        SettingsSheet.AddCustomBank -> {
            com.mcpay.ui.noir.NoirAddCustomBankSheet(
                existingCustomBanks = uiState.settings.customBanks,
                onSave = controller::saveCustomBank,
                onDismiss = controller::dismissSheet
            )
        }

        is SettingsSheet.CarrierPicker -> {
            com.mcpay.ui.noir.NoirChipPickerSheet(
                title = "CHOOSE SIM CARRIER",
                subtitle = null,
                options = SettingsLogic.supportedCarriers,
                selectedOption = sheet.selectedCarrier,
                primaryButtonText = "SAVE",
                primaryEnabled = sheet.selectedCarrier.isNotBlank(),
                secondaryButtonText = "CANCEL",
                onSelect = controller::selectCarrier,
                onPrimaryClick = controller::saveSelectedCarrier,
                onSecondaryClick = controller::dismissSheet,
                onDismiss = controller::dismissSheet
            )
        }

        is SettingsSheet.CarrierWarning -> {
            NoirMessageSheet(
                title = "USSD MAY NOT WORK ON ${sheet.carrier.uppercase()}",
                message = sheet.warning,
                buttonText = "OK",
                onDismiss = controller::dismissSheet
            )
        }

        is SettingsSheet.EditOwnUpi -> {
            EditOwnUpiSheet(
                input = sheet.input,
                errorMessage = sheet.error,
                onInputChange = controller::onOwnUpiInputChange,
                onSave = controller::saveOwnUpiId,
                onDismiss = controller::dismissSheet
            )
        }
    }
}

@Composable
private fun NoirGroupedCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(NoirShape)
            .background(NoirCard)
            .border(1.dp, NoirBorder, NoirShape)
    ) {
        content()
    }
}

@Composable
private fun SettingsAccountRow(
    title: String,
    value: String,
    onClick: () -> Unit,
    valueMuted: Boolean = false,
    warningText: String? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = NoirTypography.bodyName,
                    color = NoirText
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = value,
                    style = NoirTypography.bodySecondary.copy(fontSize = 13.sp),
                    color = if (valueMuted) NoirMutedDim else NoirMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(12.dp))
            ChevronRightIcon()
        }

        if (!warningText.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = warningText,
                style = NoirTypography.bodySecondary.copy(fontSize = 12.sp, lineHeight = 17.sp),
                color = NoirMuted
            )
        }
    }
}

@Composable
private fun SettingsPermissionRow(
    item: SettingsPermissionRowState,
    onClick: () -> Unit,
) {
    val statusColor = if (item.isGranted) NoirStatusSent else NoirStatusPending
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(
                if (!item.isGranted) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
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
                text = item.detailText,
                style = NoirTypography.bodySecondary.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = if (item.isGranted) NoirMuted else NoirStatusPending
            )
        }

        Spacer(Modifier.width(10.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .background(statusColor.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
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
            if (!item.isGranted) {
                Spacer(Modifier.width(6.dp))
                ChevronRightIcon()
            }
        }
    }
}

@Composable
private fun ChevronRightIcon() {
    Icon(
        painter = painterResource(id = R.drawable.ic_lucide_chevron_right),
        contentDescription = null,
        tint = NoirMuted,
        modifier = Modifier.size(18.dp)
    )
}

@Composable
private fun ChangeBankInstructionsSheet(
    onDialUssd: () -> Unit,
    onCallIvr: () -> Unit,
    onProceedToBankPicker: () -> Unit,
    onDismiss: () -> Unit,
) {
    NoirSheet(
        title = "CHANGE LINKED BANK",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "UPI 123Pay only allows you to link one bank account at a time. Deregistering is mandatory if you want to switch accounts or completely turn off the service.",
                style = NoirTypography.bodySecondary.copy(fontSize = 13.5.sp, lineHeight = 20.sp),
                color = NoirText
            )

            DashedDivider()

            SectionLabel(text = "OPTION A: DEREGISTER WITH *99#", color = NoirLavender)
            Text(
                text = "1. Dial *99# from your registered mobile number\n" +
                    "2. Choose option 4 (My Profile)\n" +
                    "3. Select option 7 (Deregister your current bank account profile)",
                style = NoirTypography.bodySecondary.copy(fontSize = 13.sp, lineHeight = 19.sp),
                color = NoirMuted
            )

            SectionLabel(text = "OPTION B: DEREGISTER WITH THE IVR HELPLINE", color = NoirLavender)
            Text(
                text = "1. Call the official IVR helpline from your registered mobile number\n" +
                    "2. Select your language by following the first voice prompt\n" +
                    "3. Open Account Management: follow the voice instructions to manage your profile\n" +
                    "4. Choose the deregister option: follow the voice instructions to deregister your bank account\n" +
                    "5. Confirm deactivation: follow the spoken prompt to unlink the bank account from your UPI 123Pay profile",
                style = NoirTypography.bodySecondary.copy(fontSize = 13.sp, lineHeight = 19.sp),
                color = NoirMuted
            )

            Text(
                text = "After deregistering, register your new bank account again through the *99# or IVR (123Pay) flow, then update the bank in MC'pay.",
                style = NoirTypography.bodySecondary.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
                color = NoirMutedDim
            )

            Spacer(Modifier.height(2.dp))

            Plunk(
                modifier = Modifier.fillMaxWidth(),
                faceColor = NoirCardHigh,
                edgeColor = NoirBorder,
                onClick = onDialUssd
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "OPEN DIALER WITH *99#",
                        style = NoirTypography.bodyName.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = NoirLavender,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Plunk(
                modifier = Modifier.fillMaxWidth(),
                faceColor = NoirCardHigh,
                edgeColor = NoirBorder,
                onClick = onCallIvr
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "CALL IVR",
                        style = NoirTypography.bodyName.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = NoirLavender,
                        textAlign = TextAlign.Center
                    )
                }
            }

            PlunkButton(
                text = "I'VE DONE THIS, CHANGE BANK",
                height = 48.dp,
                onClick = onProceedToBankPicker
            )

            PlunkSecondaryButton(
                text = "CANCEL",
                height = 48.dp,
                onClick = onDismiss
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipPickerSheet(
    title: String,
    subtitle: String?,
    options: List<String>,
    selectedOption: String,
    primaryButtonText: String,
    secondaryButtonText: String,
    onSelect: (String) -> Unit,
    onPrimaryClick: () -> Unit,
    onSecondaryClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    NoirSheet(
        title = title,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = NoirTypography.bodySecondary.copy(fontSize = 13.5.sp),
                    color = NoirMuted
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                options.forEach { option ->
                    val isSelected = option == selectedOption
                    Plunk(
                        faceColor = if (isSelected) NoirLavender else NoirCardHigh,
                        edgeColor = if (isSelected) NoirLavenderEdge else NoirBorder,
                        onClick = { onSelect(option) }
                    ) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option,
                                style = NoirTypography.bodyName.copy(
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                ),
                                color = if (isSelected) NoirBg else NoirText
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            PlunkButton(
                text = primaryButtonText,
                height = 48.dp,
                onClick = onPrimaryClick
            )

            PlunkSecondaryButton(
                text = secondaryButtonText,
                height = 48.dp,
                onClick = onSecondaryClick
            )
        }
    }
}

@Composable
private fun EditOwnUpiSheet(
    input: String,
    errorMessage: String?,
    onInputChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    NoirSheet(
        title = "UPDATE OWN UPI ID",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionLabel(text = "UPI ID", color = NoirMuted)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(NoirShape)
                    .background(NoirCardHigh)
                    .border(
                        width = 1.dp,
                        color = if (errorMessage != null) NoirCoralDanger else NoirBorderInput,
                        shape = NoirShape
                    )
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (input.isEmpty()) {
                    Text(
                        text = "e.g. name@bank",
                        style = NoirTypography.bodyName.copy(fontSize = 15.sp),
                        color = NoirMutedDim
                    )
                }
                BasicTextField(
                    value = input,
                    onValueChange = onInputChange,
                    textStyle = NoirTypography.bodyName.copy(fontSize = 15.sp, color = NoirText),
                    cursorBrush = SolidColor(NoirLavender),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { onSave() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    style = NoirTypography.bodySecondary.copy(fontSize = 12.sp),
                    color = NoirCoralDanger
                )
            }

            Spacer(Modifier.height(2.dp))

            PlunkButton(
                text = "SAVE",
                height = 48.dp,
                onClick = onSave
            )

            PlunkSecondaryButton(
                text = "CANCEL",
                height = 48.dp,
                onClick = onDismiss
            )
        }
    }
}
