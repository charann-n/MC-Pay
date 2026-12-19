package com.mcpay.ui.setup

import com.mcpay.data.SettingsRepository
import com.mcpay.domain.BankAndCarrierRules
import com.mcpay.domain.carrierWarning
import com.mcpay.ui.settings.SettingsLogic
import com.mcpay.ui.settings.SettingsPermissionRowState
import com.mcpay.ui.settings.UpiValidationResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Pure domain/presentation helpers for the 5-step Setup wizard (Step U8.2).
 * Contains no Android or Compose dependencies.
 */
object SetupLogic {

    const val TOTAL_STEPS = 5

    val HANDLE_SUGGESTIONS: List<String> = listOf(
        "@barodampay",
        "@oksbi",
        "@okhdfcbank",
        "@icici",
        "@paytm",
    )

    fun stepTitle(step: Int): String = when (step.coerceIn(1, TOTAL_STEPS)) {
        1 -> "Welcome"
        2 -> "Bank & Carrier"
        3 -> "Own UPI ID"
        4 -> "Permissions"
        5 -> "123Pay Activation"
        else -> ""
    }

    fun stepLabel(step: Int): String = "STEP ${step.coerceIn(1, TOTAL_STEPS)} OF $TOTAL_STEPS"

    fun nextStep(currentStep: Int): Int = (currentStep + 1).coerceAtMost(TOTAL_STEPS)

    fun previousStep(currentStep: Int): Int = (currentStep - 1).coerceAtLeast(1)

    fun validateOwnUpiId(raw: String): UpiValidationResult =
        SettingsLogic.validateAndNormalizeOwnUpiId(raw)

    fun canProceedFromStep(
        step: Int,
        selectedBank: String,
        selectedCarrier: String,
        ownUpiId: String,
    ): Boolean = when (step) {
        1 -> true
        2 -> selectedBank.isNotBlank() && selectedCarrier.isNotBlank()
        3 -> validateOwnUpiId(ownUpiId) is UpiValidationResult.Valid
        4 -> true
        5 -> true
        else -> false
    }

    fun applyHandleSuggestion(currentInput: String, handle: String): String {
        val trimmed = currentInput.trim()
        val normalizedHandle = if (handle.startsWith("@")) handle else "@$handle"
        val atIndex = trimmed.indexOf('@')
        val prefix = if (atIndex >= 0) trimmed.substring(0, atIndex) else trimmed
        return "$prefix$normalizedHandle"
    }

    fun carrierWarningForSelection(carrier: String): Pair<String, String>? {
        val cleanCarrier = carrier.trim()
        if (cleanCarrier.isEmpty()) return null
        return carrierWarning(cleanCarrier)?.let { cleanCarrier to it }
    }
}

data class SetupUiState(
    val currentStep: Int = 1,
    val selectedBank: String = "",
    val selectedCarrier: String = "",
    val customBanks: List<String> = emptyList(),
    val showAddCustomBankSheet: Boolean = false,
    val ownUpiId: String = "",
    val hasEditedUpiId: Boolean = false,
    val carrierWarningSheet: Pair<String, String>? = null,
    val permissions: List<SettingsPermissionRowState> = emptyList(),
    val isSaving: Boolean = false,
) {
    val bankOptions: List<String>
        get() = BankAndCarrierRules.buildBankPickerList(customBanks)
    val stepTitle: String get() = SetupLogic.stepTitle(currentStep)
    val stepLabel: String get() = SetupLogic.stepLabel(currentStep)
    val canGoBack: Boolean get() = currentStep > 1
    val canGoNext: Boolean
        get() = SetupLogic.canProceedFromStep(
            step = currentStep,
            selectedBank = selectedBank,
            selectedCarrier = selectedCarrier,
            ownUpiId = ownUpiId,
        )

    val upiValidationError: String?
        get() {
            if (!hasEditedUpiId && ownUpiId.isEmpty()) return null
            return when (val result = SetupLogic.validateOwnUpiId(ownUpiId)) {
                is UpiValidationResult.Invalid -> result.errorMessage
                is UpiValidationResult.Valid -> null
            }
        }
}

/**
 * Non-visual controller for the Noir Setup flow (Step U8.2).
 * Never logs UPI ID, bank, carrier, or permission states.
 */
class SetupController(
    private val saveSetup: suspend (bank: String, carrier: String, ownUpiId: String) -> Unit,
    private val scope: CoroutineScope,
    initialStep: Int = 1,
    initialBank: String = "",
    initialCarrier: String = "",
    initialOwnUpiId: String = "",
) {
    constructor(
        settingsRepository: SettingsRepository,
        scope: CoroutineScope,
        initialStep: Int = 1,
        initialBank: String = "",
        initialCarrier: String = "",
        initialOwnUpiId: String = "",
    ) : this(
        saveSetup = settingsRepository::saveSetup,
        scope = scope,
        initialStep = initialStep,
        initialBank = initialBank,
        initialCarrier = initialCarrier,
        initialOwnUpiId = initialOwnUpiId,
    )

    private val _uiState = MutableStateFlow(
        SetupUiState(
            currentStep = initialStep.coerceIn(1, SetupLogic.TOTAL_STEPS),
            selectedBank = initialBank,
            selectedCarrier = if (BankAndCarrierRules.isLegacyOtherCarrier(initialCarrier)) "" else initialCarrier,
            ownUpiId = initialOwnUpiId,
            hasEditedUpiId = initialOwnUpiId.isNotEmpty(),
        )
    )
    val uiState: StateFlow<SetupUiState> = _uiState.asStateFlow()

    fun updateCustomBanks(customBanks: List<String>) {
        _uiState.update { it.copy(customBanks = customBanks) }
    }

    fun selectBank(bank: String) {
        _uiState.update { it.copy(selectedBank = bank) }
    }

    fun openAddCustomBank() {
        _uiState.update { it.copy(showAddCustomBankSheet = true) }
    }

    fun dismissAddCustomBank() {
        _uiState.update { it.copy(showAddCustomBankSheet = false) }
    }

    fun onCustomBankAdded(normalizedName: String) {
        _uiState.update { current ->
            val updatedList = (current.customBanks + normalizedName)
                .distinctBy { it.lowercase() }
                .sortedBy { it.lowercase() }
            current.copy(
                customBanks = updatedList,
                selectedBank = normalizedName,
                showAddCustomBankSheet = false,
            )
        }
    }

    fun selectCarrier(carrier: String) {
        val warning = SetupLogic.carrierWarningForSelection(carrier)
        _uiState.update {
            it.copy(
                selectedCarrier = carrier,
                carrierWarningSheet = warning,
            )
        }
    }

    fun dismissCarrierWarning() {
        _uiState.update { it.copy(carrierWarningSheet = null) }
    }

    fun onUpiInputChanged(raw: String) {
        _uiState.update {
            it.copy(
                ownUpiId = raw.trim(),
                hasEditedUpiId = true,
            )
        }
    }

    fun onHandleSuggestionClicked(handle: String) {
        _uiState.update { current ->
            current.copy(
                ownUpiId = SetupLogic.applyHandleSuggestion(current.ownUpiId, handle),
                hasEditedUpiId = true,
            )
        }
    }

    fun updatePermissions(rows: List<SettingsPermissionRowState>) {
        _uiState.update { it.copy(permissions = rows) }
    }

    fun onNext() {
        _uiState.update { current ->
            if (!current.canGoNext || current.currentStep >= SetupLogic.TOTAL_STEPS) {
                current
            } else {
                current.copy(currentStep = SetupLogic.nextStep(current.currentStep))
            }
        }
    }

    fun onBack() {
        _uiState.update { current ->
            if (current.currentStep <= 1) {
                current
            } else {
                current.copy(currentStep = SetupLogic.previousStep(current.currentStep))
            }
        }
    }

    fun finishSetup(onSetupCompleted: () -> Unit) {
        val current = _uiState.value
        if (current.isSaving) return
        if (current.selectedBank.isBlank() || current.selectedCarrier.isBlank()) return
        val normalizedUpi = when (val validation = SetupLogic.validateOwnUpiId(current.ownUpiId)) {
            is UpiValidationResult.Valid -> validation.normalizedUpiId
            is UpiValidationResult.Invalid -> return
        }

        _uiState.update { it.copy(isSaving = true) }
        scope.launch {
            try {
                saveSetup(current.selectedBank, current.selectedCarrier, normalizedUpi)
                onSetupCompleted()
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }
}
