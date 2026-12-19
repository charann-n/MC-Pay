package com.mcpay.ui.noir

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import com.mcpay.R
import com.mcpay.domain.AmountCheck
import com.mcpay.domain.PayFunnelReducers
import com.mcpay.domain.formatCapLabel
import com.mcpay.domain.validatePaymentAmount
import com.mcpay.telephony.DialLauncher
import com.mcpay.util.PermissionUtils
import kotlinx.coroutines.delay

// ── 1. SectionLabel (Small-caps muted label §3) ───────────────────
@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = NoirMuted,
) {
    Text(
        text = text.uppercase(),
        style = NoirTypography.label.copy(color = color),
        modifier = modifier
    )
}

@Composable
fun Modifier.noirTopBarInsets(): Modifier =
    this
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
        .padding(top = 12.dp)

// ── 2. NoirHeader (48dp bordered back button + serif 34sp title §3) ─
@Composable
fun NoirHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    showBack: Boolean = true,
    applyTopInsets: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (applyTopInsets) Modifier.noirTopBarInsets() else Modifier)
            .padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showBack) {
            // 48dp square bordered back button
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(NoirShape)
                    .background(NoirCard)
                    .border(1.dp, NoirBorderInput, NoirShape)
                    .clickable(
                        role = Role.Button,
                        onClick = onBack
                    )
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_lucide_chevron_left),
                    contentDescription = null,
                    tint = NoirText,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(Modifier.width(12.dp))
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = title,
                style = NoirTypography.screenTitle
            )
        }

        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

// ── 3. LetterSquare (Bordered square avatar with uppercase initial §3)
@Composable
fun LetterSquare(
    letter: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    backgroundColor: Color = NoirCardHigh,
    borderColor: Color = NoirBorderInput,
    textColor: Color = NoirText,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(NoirShape)
            .background(backgroundColor)
            .border(1.dp, borderColor, NoirShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter.take(1).uppercase(),
            style = NoirTypography.bodyName.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
        )
    }
}

// ── 4. DashedDivider (1dp dashed line in #2E2E34 §3) ───────────────
@Composable
fun DashedDivider(
    modifier: Modifier = Modifier,
    color: Color = NoirDashed,
    dashLength: Float = 10f,
    gapLength: Float = 6f,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
    ) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashLength, gapLength), 0f)
        )
    }
}

// ── 5. NoirToggle (Square toggle, lavender when ON §3) ─────────────
@Composable
fun NoirToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    contentDescriptionText: String = "Toggle"
) {
    Box(
        modifier = modifier
            .size(48.dp) // accessible touch target
            .semantics { contentDescription = contentDescriptionText }
            .clickable(role = Role.Switch) { onCheckedChange(!checked) },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(NoirShape)
                .background(if (checked) NoirLavender else NoirCardHigh)
                .border(1.dp, if (checked) NoirLavenderEdge else NoirBorderInput, NoirShape),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_lucide_check),
                    contentDescription = null,
                    tint = NoirBg,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

// ── 6. NoirSearchField (Search box with 6dp corner & Lucide icons §3)
@Composable
fun NoirSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search name or number",
    onSearchAction: () -> Unit = {},
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(NoirShape)
            .background(NoirCard)
            .border(1.dp, NoirBorderInput, NoirShape)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_lucide_search),
                contentDescription = "Search",
                tint = NoirMuted,
                modifier = Modifier.size(20.dp)
            )

            Spacer(Modifier.width(10.dp))

            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = NoirTypography.bodySecondary.copy(fontSize = 14.sp),
                        color = NoirMuted
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    textStyle = NoirTypography.bodyName.copy(fontSize = 14.sp, color = NoirText),
                    cursorBrush = SolidColor(NoirLavender),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchAction() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (query.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(NoirShape)
                        .clickable { onQueryChange("") }
                        .semantics { contentDescription = "Clear search" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_lucide_x),
                        contentDescription = null,
                        tint = NoirMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

// ── 7. NoirListRow (List row with letter square, title, subtitle & trailing)
@Composable
fun NoirListRow(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    letter: String? = null,
    trailingText: String? = null,
    trailingStatus: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val clickModifier = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(clickModifier)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (letter != null) {
            LetterSquare(letter = letter)
            Spacer(Modifier.width(14.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = NoirTypography.bodyName,
                color = NoirText
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = NoirTypography.bodySecondary,
                color = NoirMuted
            )
        }

        if (trailingText != null || trailingStatus != null) {
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                if (trailingText != null) {
                    Text(
                        text = trailingText,
                        style = NoirTypography.bodyName.copy(
                            fontFamily = InstrumentSerif,
                            fontSize = 20.sp
                        ),
                        color = NoirText
                    )
                }
                if (trailingStatus != null) {
                    Spacer(Modifier.height(4.dp))
                    trailingStatus()
                }
            }
        }
    }
}

// ── 8. NoirKeypad (Serif digits, backspace, optional decimal §3) ───
@Composable
fun NoirKeypad(
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
    showDecimal: Boolean = false,
    onDecimal: (() -> Unit)? = null,
) {
    val rows = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9'),
        listOf(if (showDecimal) '.' else ' ', '0', '<')
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { key ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clip(NoirShape)
                            .then(
                                when (key) {
                                    ' ' -> Modifier
                                    '<' -> Modifier.clickable(
                                        role = Role.Button,
                                        onClick = onBackspace
                                    ).semantics { contentDescription = "Backspace" }
                                    '.' -> Modifier.clickable(
                                        role = Role.Button,
                                        onClick = { onDecimal?.invoke() }
                                    ).semantics { contentDescription = "Decimal point" }
                                    else -> Modifier.clickable(
                                        role = Role.Button,
                                        onClick = { onDigit(key) }
                                    ).semantics { contentDescription = key.toString() }
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        when (key) {
                            ' ' -> Unit
                            '<' -> Icon(
                                painter = painterResource(id = R.drawable.ic_lucide_delete),
                                contentDescription = null,
                                tint = NoirText,
                                modifier = Modifier.size(26.dp)
                            )
                            '.' -> Text(
                                text = "•",
                                style = NoirTypography.keypadDigit.copy(fontSize = 32.sp),
                                textAlign = TextAlign.Center
                            )
                            else -> Text(
                                text = key.toString(),
                                style = NoirTypography.keypadDigit,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── 9. NoirSheet (Bottom sheet with small-caps title, close X, 14dp top corners §3)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoirSheet(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    showCloseButton: Boolean = true,
    content: @Composable () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = NoirCard,
        shape = NoirSheetShape,
        scrimColor = Color.Black.copy(alpha = 0.65f),
        dragHandle = null,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            // Header: small caps title + optional Close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel(
                    text = title,
                    color = NoirMuted,
                    modifier = Modifier.weight(1f)
                )

                if (showCloseButton) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_lucide_x),
                            contentDescription = "Close",
                            tint = NoirText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            content()

            Spacer(Modifier.height(16.dp))
        }
    }
}

// ── 10. NoirChoiceSheet & NoirMessageSheet ───────────────────────

enum class NoirSheetButtonStyle {
    PRIMARY_LAVENDER,
    SECONDARY_WHITE,
    CARD_DARK,
}

data class NoirSheetButtonSpec(
    val text: String,
    val style: NoirSheetButtonStyle,
    val enabled: Boolean = true,
    val contentDescription: String? = null,
    val onClick: () -> Unit,
)

/**
 * Reusable Noir bottom sheet with small-caps title, optional close X, optional header content,
 * Sora 14sp muted body text, and a vertical stack of full-width Plunk buttons (48dp+ tall).
 */
@Composable
fun NoirChoiceSheet(
    title: String,
    message: String,
    buttons: List<NoirSheetButtonSpec>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    showCloseButton: Boolean = true,
    headerContent: (@Composable () -> Unit)? = null,
) {
    NoirSheet(
        title = title,
        onDismiss = onDismiss,
        showCloseButton = showCloseButton,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (headerContent != null) {
                headerContent()
            }

            if (message.isNotEmpty()) {
                Text(
                    text = message,
                    style = NoirTypography.bodySecondary.copy(
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    ),
                    color = NoirMuted
                )
            }

            Spacer(Modifier.height(4.dp))

            buttons.forEach { spec ->
                val cdModifier = if (!spec.contentDescription.isNullOrBlank()) {
                    Modifier.semantics { contentDescription = spec.contentDescription }
                } else {
                    Modifier
                }

                when (spec.style) {
                    NoirSheetButtonStyle.PRIMARY_LAVENDER -> {
                        PlunkButton(
                            text = spec.text,
                            enabled = spec.enabled,
                            onClick = spec.onClick,
                            height = 48.dp,
                            modifier = cdModifier
                        )
                    }
                    NoirSheetButtonStyle.SECONDARY_WHITE -> {
                        PlunkSecondaryButton(
                            text = spec.text,
                            enabled = spec.enabled,
                            onClick = spec.onClick,
                            height = 48.dp,
                            modifier = cdModifier
                        )
                    }
                    NoirSheetButtonStyle.CARD_DARK -> {
                        Plunk(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(cdModifier),
                            faceColor = NoirCardHigh,
                            edgeColor = NoirBorder,
                            enabled = spec.enabled,
                            onClick = spec.onClick
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = spec.text,
                                    style = NoirTypography.bodyName.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    ),
                                    color = NoirText,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Simple Noir info/error bottom sheet with a single OK Plunk button.
 */
@Composable
fun NoirMessageSheet(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    buttonText: String = "OK",
    showCloseButton: Boolean = true,
) {
    NoirChoiceSheet(
        title = title,
        message = message,
        buttons = listOf(
            NoirSheetButtonSpec(
                text = buttonText,
                style = NoirSheetButtonStyle.PRIMARY_LAVENDER,
                contentDescription = buttonText,
                onClick = onDismiss
            )
        ),
        onDismiss = onDismiss,
        showCloseButton = showCloseButton,
        modifier = modifier
    )
}

// ── 11. Shared Whole-Rupee Amount Follow-Up Sheet ────────────────
/**
 * Shared "HOW MUCH DID YOU PAY?" bottom sheet used by both Home USSD follow-up and Payment Detail.
 * Whole rupees only (no decimal keypad), ₹10,000 cap enforced, amber cap label shown only on refusal.
 */
@Composable
fun NoirWholeRupeeAmountSheet(
    initialAmountRupees: String = "",
    onSave: (Long) -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
) {
    var amountText by rememberSaveable { mutableStateOf(initialAmountRupees) }
    var showCapLabel by remember { mutableStateOf(false) }
    var capHitNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(showCapLabel, capHitNonce) {
        if (showCapLabel) {
            delay(2500L)
            showCapLabel = false
        }
    }

    val amountRupees = amountText.toLongOrNull() ?: 0L
    val canSave = validatePaymentAmount(amountRupees) == AmountCheck.Valid

    NoirSheet(
        title = "HOW MUCH DID YOU PAY?",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (amountText.isNotEmpty()) "₹$amountText" else "₹0",
                style = NoirTypography.bigAmount.copy(
                    fontSize = 52.sp,
                    color = if (amountText.isNotEmpty()) NoirText else NoirMuted.copy(alpha = 0.35f),
                    textAlign = TextAlign.Center
                )
            )

            Spacer(Modifier.height(6.dp))

            val capAlpha by animateFloatAsState(
                targetValue = if (showCapLabel) 1f else 0f,
                animationSpec = tween(durationMillis = 160),
                label = "FollowUpCapLabelFade"
            )
            SectionLabel(
                text = formatCapLabel(),
                color = NoirStatusPending,
                modifier = Modifier
                    .graphicsLayer { alpha = capAlpha }
                    .then(if (!showCapLabel) Modifier.clearAndSetSemantics {} else Modifier)
            )

            Spacer(Modifier.height(14.dp))

            NoirKeypad(
                onDigit = { digit ->
                    val res = PayFunnelReducers.onAmountDigitChecked(amountText, digit)
                    amountText = res.value
                    if (res.capHit) {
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

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PlunkSecondaryButton(
                    text = "SKIP",
                    onClick = onSkip,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Skip" },
                    height = 48.dp
                )
                PlunkButton(
                    text = "SAVE",
                    enabled = canSave,
                    onClick = {
                        if (canSave) onSave(amountRupees)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Save" },
                    height = 48.dp
                )
            }
        }
    }
}

@Composable
fun GrantAllPermissionsButton(
    allGranted: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        onRefresh()
        val denied = results.filterValues { !it }.keys
        val activity = with(DialLauncher) { context.findActivity() }
        val anyPermanentlyDenied = activity != null && denied.any { perm ->
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
        }
        if (anyPermanentlyDenied) {
            PermissionUtils.openAppDetailsSettings(context)
        } else if (!PermissionUtils.canDrawOverlays(context)) {
            PermissionUtils.openOverlaySettings(context)
        }
    }

    PlunkButton(
        text = if (allGranted) "All permissions granted" else "Grant all permissions",
        enabled = !allGranted,
        onClick = {
            val missing = PermissionUtils.getMissingRuntimePermissions(context)
            when {
                missing.isNotEmpty() -> launcher.launch(missing.toTypedArray())
                !PermissionUtils.canDrawOverlays(context) -> PermissionUtils.openOverlaySettings(context)
                else -> onRefresh()
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = if (allGranted) "All permissions granted" else "Grant all permissions"
            }
    )
}
