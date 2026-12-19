package com.mcpay.ui.noir

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mcpay.domain.BankAndCarrierRules
import com.mcpay.domain.carrierWarning

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoirChipPickerSheet(
    title: String,
    subtitle: String?,
    options: List<String>,
    selectedOption: String,
    primaryButtonText: String,
    primaryEnabled: Boolean = true,
    secondaryButtonText: String,
    extraActionLabel: String? = null,
    onExtraActionClick: (() -> Unit)? = null,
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

                if (extraActionLabel != null && onExtraActionClick != null) {
                    Plunk(
                        faceColor = NoirCardHigh,
                        edgeColor = NoirBorder,
                        onClick = onExtraActionClick
                    ) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = extraActionLabel,
                                style = NoirTypography.bodyName.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = NoirLavender
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            PlunkButton(
                text = primaryButtonText,
                enabled = primaryEnabled,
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
fun NoirAddCustomBankSheet(
    existingCustomBanks: List<String>,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var input by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun attemptSave() {
        when (val result = BankAndCarrierRules.validateCustomBankName(input, existingCustomBanks)) {
            is BankAndCarrierRules.CustomBankValidation.Invalid -> {
                errorMessage = result.error
            }
            is BankAndCarrierRules.CustomBankValidation.Valid -> {
                onSave(result.normalizedName)
            }
        }
    }

    NoirSheet(
        title = BankAndCarrierRules.MY_BANK_ISNT_LISTED.uppercase(),
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionLabel(text = BankAndCarrierRules.CUSTOM_BANK_FIELD_LABEL.uppercase(), color = NoirMuted)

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
                if (input.isEmpty()) {
                    Text(
                        text = BankAndCarrierRules.CUSTOM_BANK_FIELD_LABEL,
                        style = NoirTypography.bodyName.copy(fontSize = 15.sp),
                        color = NoirMutedDim
                    )
                }
                BasicTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        errorMessage = null
                    },
                    textStyle = NoirTypography.bodyName.copy(fontSize = 15.sp, color = NoirText),
                    cursorBrush = SolidColor(NoirLavender),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { attemptSave() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text(
                text = BankAndCarrierRules.CUSTOM_BANK_HINT,
                style = NoirTypography.bodySecondary.copy(fontSize = 12.5.sp),
                color = NoirMuted
            )

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage!!,
                    style = NoirTypography.bodySecondary.copy(fontSize = 12.5.sp),
                    color = NoirStatusPending
                )
            }

            Spacer(Modifier.height(4.dp))

            PlunkButton(
                text = "SAVE",
                enabled = input.isNotBlank(),
                height = 48.dp,
                onClick = { attemptSave() }
            )

            PlunkSecondaryButton(
                text = "CANCEL",
                height = 48.dp,
                onClick = onDismiss
            )
        }
    }
}

/**
 * Carrier picker + optional warning flow used when saved carrier is legacy OTHER
 * before the next payment.
 */
@Composable
fun NoirLegacyCarrierPromptFlow(
    onCarrierSaved: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedCarrier by remember { mutableStateOf("") }
    var pendingWarning by remember { mutableStateOf<Pair<String, String>?>(null) }

    if (pendingWarning == null) {
        NoirChipPickerSheet(
            title = "SELECT YOUR SIM CARRIER",
            subtitle = "Please choose your SIM carrier before continuing.",
            options = BankAndCarrierRules.PICKER_CARRIERS,
            selectedOption = selectedCarrier,
            primaryButtonText = "CONTINUE",
            primaryEnabled = selectedCarrier.isNotBlank(),
            secondaryButtonText = "CANCEL",
            onSelect = { selectedCarrier = it },
            onPrimaryClick = {
                val chosen = selectedCarrier
                if (chosen.isBlank()) return@NoirChipPickerSheet
                val warning = carrierWarning(chosen)
                if (warning != null) {
                    pendingWarning = chosen to warning
                } else {
                    onCarrierSaved(chosen)
                }
            },
            onSecondaryClick = onDismiss,
            onDismiss = onDismiss
        )
    } else {
        val (chosen, warning) = pendingWarning!!
        NoirChoiceSheet(
            title = "$chosen CARRIER NOTICE".uppercase(),
            message = warning,
            buttons = listOf(
                NoirSheetButtonSpec(
                    text = "OK",
                    style = NoirSheetButtonStyle.PRIMARY_LAVENDER,
                    onClick = {
                        pendingWarning = null
                        onCarrierSaved(chosen)
                    }
                )
            ),
            onDismiss = {
                pendingWarning = null
                onCarrierSaved(chosen)
            }
        )
    }
}
