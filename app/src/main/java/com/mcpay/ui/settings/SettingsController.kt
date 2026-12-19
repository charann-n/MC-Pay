package com.mcpay.ui.settings

import com.mcpay.data.SettingsRepository
import com.mcpay.data.UserSettings
import com.mcpay.data.db.Transaction
import com.mcpay.data.db.TransactionDirection
import com.mcpay.data.db.TransactionRail
import com.mcpay.data.db.TransactionStatus
import com.mcpay.domain.BankAndCarrierRules
import com.mcpay.domain.UpiQrParser
import com.mcpay.domain.carrierWarning
import com.mcpay.telephony.PaymentSessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsProfileCardState(
    val title: String,
    val subtitle: String,
    val avatarLetter: String,
    val isUpiSet: Boolean,
)

data class SettingsPermissionRowState(
    val permission: String,
    val title: String,
    val statusLabel: String,
    val detailText: String,
    val isGranted: Boolean,
    val isSpecialOverlay: Boolean = false,
    val whyText: String = "",
)

sealed interface UpiValidationResult {
    data class Valid(val normalizedUpiId: String) : UpiValidationResult
    data class Invalid(val errorMessage: String) : UpiValidationResult
}

sealed interface SettingsSheet {
    data object None : SettingsSheet
    data object ChangeBankInstructions : SettingsSheet
    data class BankPicker(val selectedBank: String) : SettingsSheet
    data object AddCustomBank : SettingsSheet
    data class CarrierPicker(val selectedCarrier: String) : SettingsSheet
    data class CarrierWarning(val carrier: String, val warning: String) : SettingsSheet
    data class EditOwnUpi(val input: String, val error: String? = null) : SettingsSheet
}

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val profileCard: SettingsProfileCardState = SettingsLogic.buildProfileCard(UserSettings()),
    val carrierWarningText: String? = SettingsLogic.carrierWarningMessage(UserSettings().carrier),
    val permissions: List<SettingsPermissionRowState> = emptyList(),
    val appVersionDisplay: String = "v0.1.0",
    val activeSheet: SettingsSheet = SettingsSheet.None,
) {
    val bankOptions: List<String>
        get() = BankAndCarrierRules.buildBankPickerList(settings.customBanks)

    val carrierDisplay: String
        get() = if (BankAndCarrierRules.carrierNeedsSelection(settings.carrier)) "Not chosen" else settings.carrier
}

/**
 * Pure domain/presentation helpers for Settings (no Android or Compose types).
 */
object SettingsLogic {

    val supportedBanks: List<String> = SettingsRepository.SUPPORTED_BANKS
    val supportedCarriers: List<String> = SettingsRepository.SUPPORTED_CARRIERS

    const val OWN_UPI_ERROR_MESSAGE = "Please enter a valid UPI ID (e.g. name@bank)"

    fun buildProfileCard(settings: UserSettings): SettingsProfileCardState {
        val trimmedUpi = settings.ownUpiId.trim()
        val bankLabel = settings.bank.trim().ifBlank { "No bank linked" }
        val carrierLabel = settings.carrier.trim().ifBlank { "No carrier" }
        val avatarLetter = if (trimmedUpi.isNotEmpty()) {
            trimmedUpi.first().uppercaseChar().toString()
        } else {
            "?"
        }
        return SettingsProfileCardState(
            title = trimmedUpi.ifBlank { "Add your UPI ID" },
            subtitle = "$bankLabel · $carrierLabel",
            avatarLetter = avatarLetter,
            isUpiSet = trimmedUpi.isNotEmpty(),
        )
    }

    fun validateAndNormalizeOwnUpiId(raw: String): UpiValidationResult {
        val normalized = UpiQrParser.validateAndNormalizeUpiId(raw)
        return if (normalized != null) {
            UpiValidationResult.Valid(normalized)
        } else {
            UpiValidationResult.Invalid(OWN_UPI_ERROR_MESSAGE)
        }
    }

    fun carrierWarningMessage(carrier: String): String? = carrierWarning(carrier)

    fun formatPermissionRow(
        permission: String,
        title: String,
        deniedConsequence: String,
        isGranted: Boolean,
        isSpecialOverlay: Boolean = false,
        whyText: String = "",
    ): SettingsPermissionRowState {
        return SettingsPermissionRowState(
            permission = permission,
            title = title,
            statusLabel = if (isGranted) "GRANTED" else "NOT GRANTED",
            detailText = if (isGranted) "Enabled" else deniedConsequence,
            isGranted = isGranted,
            isSpecialOverlay = isSpecialOverlay,
            whyText = whyText,
        )
    }

    fun formatVersionLabel(versionName: String?): String {
        val clean = versionName?.trim()?.ifBlank { null } ?: "0.1.0"
        return "v$clean"
    }
}

/**
 * Non-visual controller for Settings screen (UI_REDESIGN_SPEC.md §5.9, Step U7.2).
 * Contains no Compose dependencies and never logs personal values.
 */
class SettingsController(
    settingsFlow: Flow<UserSettings>,
    private val updateBank: suspend (String) -> Unit,
    private val updateCarrier: suspend (String) -> Unit,
    private val updateOwnUpiId: suspend (String) -> Unit,
    private val scope: CoroutineScope,
    appVersionName: String? = null,
    private val addCustomBank: suspend (String) -> BankAndCarrierRules.CustomBankValidation = {
        BankAndCarrierRules.CustomBankValidation.Valid(it)
    },
) {
    constructor(
        settingsRepository: SettingsRepository,
        scope: CoroutineScope,
        appVersionName: String? = null,
    ) : this(
        settingsFlow = settingsRepository.settingsFlow,
        updateBank = settingsRepository::updateBank,
        updateCarrier = settingsRepository::updateCarrier,
        updateOwnUpiId = settingsRepository::updateOwnUpiId,
        scope = scope,
        appVersionName = appVersionName,
        addCustomBank = settingsRepository::addCustomBank,
    )

    private val _uiState = MutableStateFlow(
        SettingsUiState(appVersionDisplay = SettingsLogic.formatVersionLabel(appVersionName))
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            settingsFlow.collect { updated ->
                _uiState.update { current ->
                    current.copy(
                        settings = updated,
                        profileCard = SettingsLogic.buildProfileCard(updated),
                        carrierWarningText = SettingsLogic.carrierWarningMessage(updated.carrier),
                    )
                }
            }
        }
    }

    fun updatePermissions(rows: List<SettingsPermissionRowState>) {
        _uiState.update { it.copy(permissions = rows) }
    }

    fun openChangeBank() {
        _uiState.update { it.copy(activeSheet = SettingsSheet.ChangeBankInstructions) }
    }

    fun proceedToBankPicker() {
        _uiState.update {
            it.copy(activeSheet = SettingsSheet.BankPicker(selectedBank = it.settings.bank))
        }
    }

    fun backToChangeBankInstructions() {
        _uiState.update { it.copy(activeSheet = SettingsSheet.ChangeBankInstructions) }
    }

    fun selectBank(bank: String) {
        _uiState.update { current ->
            if (current.activeSheet is SettingsSheet.BankPicker) {
                current.copy(activeSheet = SettingsSheet.BankPicker(selectedBank = bank))
            } else {
                current
            }
        }
    }

    fun saveSelectedBank() {
        val sheet = _uiState.value.activeSheet as? SettingsSheet.BankPicker ?: return
        val newBank = sheet.selectedBank
        _uiState.update { it.copy(activeSheet = SettingsSheet.None) }
        scope.launch {
            updateBank(newBank)
        }
    }

    fun openAddCustomBank() {
        _uiState.update { it.copy(activeSheet = SettingsSheet.AddCustomBank) }
    }

    fun saveCustomBank(normalizedName: String) {
        _uiState.update { it.copy(activeSheet = SettingsSheet.None) }
        scope.launch {
            addCustomBank(normalizedName)
        }
    }

    fun openCarrierPicker() {
        _uiState.update {
            val currentCarrier = if (BankAndCarrierRules.carrierNeedsSelection(it.settings.carrier)) {
                ""
            } else {
                it.settings.carrier
            }
            it.copy(activeSheet = SettingsSheet.CarrierPicker(selectedCarrier = currentCarrier))
        }
    }

    fun selectCarrier(carrier: String) {
        _uiState.update { current ->
            if (current.activeSheet is SettingsSheet.CarrierPicker) {
                current.copy(activeSheet = SettingsSheet.CarrierPicker(selectedCarrier = carrier))
            } else {
                current
            }
        }
    }

    fun saveSelectedCarrier() {
        val sheet = _uiState.value.activeSheet as? SettingsSheet.CarrierPicker ?: return
        val chosenCarrier = sheet.selectedCarrier
        val warning = SettingsLogic.carrierWarningMessage(chosenCarrier)
        val nextSheet = if (warning != null) {
            SettingsSheet.CarrierWarning(carrier = chosenCarrier, warning = warning)
        } else {
            SettingsSheet.None
        }
        _uiState.update { it.copy(activeSheet = nextSheet) }
        scope.launch {
            updateCarrier(chosenCarrier)
        }
    }

    fun openEditOwnUpi() {
        _uiState.update {
            it.copy(activeSheet = SettingsSheet.EditOwnUpi(input = it.settings.ownUpiId, error = null))
        }
    }

    fun onOwnUpiInputChange(raw: String) {
        _uiState.update { current ->
            if (current.activeSheet is SettingsSheet.EditOwnUpi) {
                current.copy(activeSheet = SettingsSheet.EditOwnUpi(input = raw.trim(), error = null))
            } else {
                current
            }
        }
    }

    fun saveOwnUpiId() {
        val sheet = _uiState.value.activeSheet as? SettingsSheet.EditOwnUpi ?: return
        when (val result = SettingsLogic.validateAndNormalizeOwnUpiId(sheet.input)) {
            is UpiValidationResult.Invalid -> {
                _uiState.update {
                    it.copy(
                        activeSheet = SettingsSheet.EditOwnUpi(
                            input = sheet.input,
                            error = result.errorMessage
                        )
                    )
                }
            }
            is UpiValidationResult.Valid -> {
                _uiState.update { it.copy(activeSheet = SettingsSheet.None) }
                scope.launch {
                    updateOwnUpiId(result.normalizedUpiId)
                }
            }
        }
    }

    fun dismissSheet() {
        _uiState.update { it.copy(activeSheet = SettingsSheet.None) }
    }
}
