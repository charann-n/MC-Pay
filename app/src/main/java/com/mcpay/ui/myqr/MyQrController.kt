package com.mcpay.ui.myqr

import android.graphics.Bitmap
import com.mcpay.data.SettingsRepository
import com.mcpay.data.UserSettings
import com.mcpay.domain.MyQrAmountLogic
import com.mcpay.domain.buildUpiQrPayload
import com.mcpay.domain.parseTypedAmountToPaise
import com.mcpay.util.QrCodeGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI state for My QR screen. Contains no Compose dependencies.
 * Custom amount fields are strictly in-memory and never persisted or logged.
 */
data class MyQrUiState(
    val isLoaded: Boolean = false,
    val upiId: String = "",
    val basePayload: String? = null,
    val activePayload: String? = null,
    val formattedPhone: String? = null,
    val customAmountPaise: Long? = null,
    val showAmountSheet: Boolean = false,
    val sheetTypedAmount: String = "",
    val sheetParsedPaise: Long? = null,
    val qrBitmap: Bitmap? = null,
    val isGenerating: Boolean = false,
) {
    val hasValidUpiId: Boolean get() = basePayload != null
    val isFixedAmountOn: Boolean get() = customAmountPaise != null
    val canShowSheetQr: Boolean get() = sheetParsedPaise != null && sheetParsedPaise > 0L
}

/**
 * Non-visual controller for the My QR screen (Step U5.2).
 * Loads saved UPI ID, builds UPI QR payloads, generates/caches bitmaps off the main thread,
 * manages the temporary in-memory amount, and exposes the copy action.
 */
class MyQrController(
    settingsFlow: Flow<UserSettings>,
    private val scope: CoroutineScope,
    private val qrGenerator: suspend (payload: String, upiId: String) -> Bitmap? = { payload, upiId ->
        QrCodeGenerator.generateQrBitmap(payload = payload, upiId = upiId)
    },
) {
    constructor(
        settingsRepository: SettingsRepository,
        scope: CoroutineScope,
    ) : this(settingsRepository.settingsFlow, scope)

    private val _uiState = MutableStateFlow(MyQrUiState())
    val uiState: StateFlow<MyQrUiState> = _uiState.asStateFlow()

    private var qrGenerationJob: Job? = null

    init {
        scope.launch {
            settingsFlow
                .map { it.ownUpiId.trim() }
                .distinctUntilChanged()
                .collect { savedUpiId ->
                    onUpiIdChanged(savedUpiId)
                }
        }
    }

    private fun onUpiIdChanged(savedUpiId: String) {
        val basePayload = buildUpiQrPayload(savedUpiId)
        val formattedPhone = if (basePayload != null) {
            MyQrAmountLogic.extractFormattedPhoneFromUpiId(savedUpiId)
        } else null
        val customAmount = _uiState.value.customAmountPaise
        val activePayload = if (basePayload != null) {
            buildUpiQrPayload(savedUpiId, customAmount) ?: basePayload
        } else null

        _uiState.update { current ->
            current.copy(
                isLoaded = true,
                upiId = savedUpiId,
                basePayload = basePayload,
                activePayload = activePayload,
                formattedPhone = formattedPhone,
                qrBitmap = if (basePayload == null) null else current.qrBitmap,
                isGenerating = activePayload != null,
            )
        }

        if (activePayload != null) {
            regenerateBitmap(activePayload, savedUpiId)
        } else {
            qrGenerationJob?.cancel()
        }
    }

    private fun regenerateBitmap(payload: String, upiId: String) {
        qrGenerationJob?.cancel()
        qrGenerationJob = scope.launch {
            _uiState.update { it.copy(isGenerating = true) }
            val bitmap = qrGenerator(payload, upiId)
            _uiState.update { current ->
                // Only apply if payload is still current
                if (current.activePayload == payload) {
                    current.copy(qrBitmap = bitmap, isGenerating = false)
                } else {
                    current
                }
            }
        }
    }

    /**
     * Handles the "Fixed amount" toggle switch.
     * - Turning ON opens the Fixed Amount sheet with a fresh input (toggle stays OFF until SHOW QR).
     * - Turning OFF clears the custom amount immediately and regenerates the plain QR.
     */
    fun onFixedAmountToggleChanged(checked: Boolean) {
        val current = _uiState.value
        if (!current.hasValidUpiId) return

        if (checked) {
            _uiState.update {
                it.copy(
                    showAmountSheet = true,
                    sheetTypedAmount = "",
                    sheetParsedPaise = null,
                )
            }
        } else {
            clearFixedAmount()
        }
    }

    private fun clearFixedAmount() {
        val current = _uiState.value
        val plainPayload = buildUpiQrPayload(current.upiId)
        _uiState.update {
            it.copy(
                customAmountPaise = null,
                showAmountSheet = false,
                sheetTypedAmount = "",
                sheetParsedPaise = null,
                activePayload = plainPayload,
                isGenerating = plainPayload != null,
            )
        }
        if (plainPayload != null) {
            regenerateBitmap(plainPayload, current.upiId)
        }
    }

    /**
     * Handles a keypad press inside the Fixed Amount sheet ('0'..'9', '.', or '<' backspace).
     */
    fun onKeypadKey(key: Char) {
        _uiState.update { current ->
            val nextText = MyQrAmountLogic.onDecimalAmountKey(current.sheetTypedAmount, key)
            val parsed = parseTypedAmountToPaise(nextText)
            current.copy(
                sheetTypedAmount = nextText,
                sheetParsedPaise = parsed,
            )
        }
    }

    /**
     * Commits the valid sheet amount (> 0) and triggers off-main-thread QR regeneration.
     */
    fun onShowQr() {
        val current = _uiState.value
        val paise = current.sheetParsedPaise
        if (paise == null || paise <= 0L || !current.hasValidUpiId) return

        val nextPayload = buildUpiQrPayload(current.upiId, paise) ?: return
        _uiState.update {
            it.copy(
                customAmountPaise = paise,
                activePayload = nextPayload,
                showAmountSheet = false,
                isGenerating = true,
            )
        }
        regenerateBitmap(nextPayload, current.upiId)
    }

    /**
     * Closes the Fixed Amount sheet without applying changes (leaves toggle in previous state).
     */
    fun onDismissAmountSheet() {
        _uiState.update {
            it.copy(
                showAmountSheet = false,
                sheetTypedAmount = "",
                sheetParsedPaise = null,
            )
        }
    }

    /**
     * Returns the saved UPI ID to copy to the clipboard, or null if no valid UPI ID is set.
     */
    fun copyUpiId(): String? {
        val state = _uiState.value
        return state.upiId.takeIf { state.hasValidUpiId && it.isNotBlank() }
    }

    /**
     * Clears any temporary in-memory amount state when leaving the screen.
     */
    fun resetTemporaryAmount() {
        val current = _uiState.value
        if (current.customAmountPaise != null || current.showAmountSheet || current.sheetTypedAmount.isNotEmpty()) {
            clearFixedAmount()
        }
    }
}
