package com.mcpay.telephony

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.telecom.TelecomManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.mcpay.data.db.Transaction
import com.mcpay.data.db.TransactionStatus
import com.mcpay.data.repository.TransactionRepository
import com.mcpay.domain.DialIntentBuilder
import com.mcpay.domain.PaymentRailType
import com.mcpay.domain.PreDialPromptKind
import com.mcpay.domain.USSD_ANSWER_TIMEOUT_MS
import com.mcpay.domain.USSD_MIN_RESUME_DELAY_MS
import com.mcpay.domain.USSD_OVERLAY_MAX_MS
import com.mcpay.domain.allowsCallOverlayAndVolume
import com.mcpay.util.AmountUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Payment Session States (restored with call/overlay phases; no SMS phase).
 */
enum class PaymentSessionState {
    IDLE,
    DIALING,
    IN_CALL_1,
    CANCELLED,
}

typealias PaymentRailType = com.mcpay.domain.PaymentRailType

/**
 * PaymentSessionManager: Manages payment session lifecycle, call-state tracking,
 * overlays, volume lowering/restoring, and the confirmation reminder notification.
 */
class PaymentSessionManager(
    private val context: Context,
    private val transactionRepository: TransactionRepository,
    private val callStateCoordinator: CallStateCoordinator,
    private val volumeController: VolumeController,
    private val inCallOverlayManager: InCallOverlayManager,
    private val ussdOverlayManager: UssdOverlayManager,
    private val notificationGuide: NotificationGuide,
) {
    companion object {
        const val DIALING_TIMEOUT_MS = 15_000L // 15 seconds
        const val CALL_1_WATCHDOG_MS = 40_000L // 40 seconds

        /**
         * Pure transition for user-initiated cancel: only updates a PENDING row to FAILED.
         * Safe to call twice; returns null if tx is null or not PENDING (e.g. SUCCESS, FAILED, CANCELLED, UNKNOWN).
         */
        fun cancelPendingTransaction(tx: Transaction?): Transaction? {
            if (tx == null || tx.status != TransactionStatus.PENDING) return null
            return tx.copy(status = TransactionStatus.FAILED)
        }

        /**
         * Pure gate for whether the "Did your payment succeed?" outcome sheet may be shown
         * for [tx]. Returns false if the payment was cancelled or is no longer PENDING.
         */
        fun shouldTriggerOutcomeSheet(
            tx: Transaction?,
            promptedIds: Set<Long>,
            cancelledTxId: Long?,
            sessionState: PaymentSessionState,
        ): Boolean {
            if (tx == null || tx.status != TransactionStatus.PENDING) return false
            if (promptedIds.contains(tx.id)) return false
            if (cancelledTxId == tx.id) return false
            if (sessionState == PaymentSessionState.CANCELLED) return false
            return true
        }
    }

    private val scope = CoroutineScope(Dispatchers.Main)

    private val _activeRail = MutableStateFlow(PaymentRailType.IVR)
    val activeRail: StateFlow<PaymentRailType> = _activeRail.asStateFlow()

    private val _sessionState = MutableStateFlow(PaymentSessionState.IDLE)
    val sessionState: StateFlow<PaymentSessionState> = _sessionState.asStateFlow()

    private val _awaitingOutcomeTxId = MutableStateFlow<Long?>(null)
    val awaitingOutcomeTxId: StateFlow<Long?> = _awaitingOutcomeTxId.asStateFlow()

    private val _lastTransactionStatus = MutableStateFlow<TransactionStatus?>(null)
    val lastTransactionStatus: StateFlow<TransactionStatus?> = _lastTransactionStatus.asStateFlow()

    // Fires the transaction ID when a payment reaches terminal status (SUCCESS)
    // allowing a foregrounded app to navigate to ResultScreen
    private val _activeResultEvent = MutableSharedFlow<Long>(extraBufferCapacity = 1)
    val activeResultEvent: SharedFlow<Long> = _activeResultEvent.asSharedFlow()

    private var activeTransactionId: Long? = null
    private var ussdOverlayTimeoutJob: Job? = null
    private val promptedPaymentIds = mutableSetOf<Long>()

    private var call1StartTime = 0L
    private var dialingTimeoutJob: Job? = null
    private var call1WatchdogJob: Job? = null
    private var overlayCancelHandledForTxId: Long? = null
    private var currentIvrInstruction: String =
        DialIntentBuilder.buildPreDialPrompt(PreDialPromptKind.IVR).message

    init {
        scope.launch {
            callStateCoordinator.callState.collect { telephonyState ->
                handleTelephonyState(telephonyState)
            }
        }
    }

    var ussdDialStartTime: Long = 0L
        private set

    /**
     * Starts a USSD session (direct-mobile or UPI-ID) and shows the USSD overlay
     * right after the dialer launches (or falls back to notification instruction text).
     */
    fun startUssdSession(
        transactionId: Long,
        upiId: String,
        payeeName: String?,
        expectedAmountPaise: Long?,
        showOverlay: Boolean = true,
        isDirectMobile: Boolean = false,
        instructionText: String = DialIntentBuilder.buildPreDialPrompt(
            if (isDirectMobile) PreDialPromptKind.USSD_DIRECT_MOBILE else PreDialPromptKind.USSD_UPI_ID
        ).message,
    ) {
        cleanupCall1UiAndAudio()

        _activeRail.value = PaymentRailType.USSD
        activeTransactionId = transactionId
        _awaitingOutcomeTxId.value = transactionId
        overlayCancelHandledForTxId = null
        ussdDialStartTime = System.currentTimeMillis()
        _sessionState.value = PaymentSessionState.DIALING
        _lastTransactionStatus.value = TransactionStatus.PENDING

        val canOverlay = Settings.canDrawOverlays(context)
        if (showOverlay && canOverlay) {
            val amountHint = expectedAmountPaise?.let { "Amount: ${AmountUtils.formatRupees(it)}" }
            ussdOverlayManager.showOverlay(
                upiId = upiId,
                payeeName = payeeName,
                amountHint = amountHint,
                instructionText = instructionText,
                isDirectMobile = isDirectMobile,
                onClose = {
                    dismissUssdOverlay()
                }
            )

            ussdOverlayTimeoutJob?.cancel()
            ussdOverlayTimeoutJob = scope.launch {
                delay(USSD_OVERLAY_MAX_MS)
                dismissUssdOverlay()
            }
        }

        notificationGuide.showConfirmPaymentNotification(
            instructionText = if (!canOverlay) instructionText else null
        )
    }

    fun getActiveTransactionId(): Long? = activeTransactionId

    fun markUssdPrompted(transactionId: Long) {
        promptedPaymentIds.add(transactionId)
    }

    fun isUssdPrompted(transactionId: Long): Boolean = promptedPaymentIds.contains(transactionId)

    fun shouldTriggerOutcomeSheet(tx: Transaction?): Boolean = shouldTriggerOutcomeSheet(
        tx = tx,
        promptedIds = promptedPaymentIds,
        cancelledTxId = overlayCancelHandledForTxId,
        sessionState = _sessionState.value,
    )

    /**
     * Confirms payment success (from the user outcome sheet or resolve later).
     */
    fun confirmUssdSuccess(transactionId: Long, finalAmountPaise: Long? = null) {
        markUssdPrompted(transactionId)
        scope.launch(Dispatchers.IO) {
            val tx = transactionRepository.getTransactionById(transactionId)
            if (tx != null) {
                val updated = tx.copy(
                    status = TransactionStatus.SUCCESS,
                    amountPaise = finalAmountPaise ?: tx.amountPaise
                )
                transactionRepository.updateTransaction(updated)
                _lastTransactionStatus.value = TransactionStatus.SUCCESS
                _activeResultEvent.emit(transactionId)
            }
        }
        _sessionState.value = PaymentSessionState.IDLE
        activeTransactionId = null
        _awaitingOutcomeTxId.value = null
        dismissUssdOverlay()
        cleanupCall1UiAndAudio()
        notificationGuide.cancelConfirmPaymentNotification()
    }

    /**
     * Confirms payment failure / cancellation.
     */
    fun confirmUssdFailure(transactionId: Long) {
        markUssdPrompted(transactionId)
        scope.launch(Dispatchers.IO) {
            val tx = transactionRepository.getTransactionById(transactionId)
            if (tx != null) {
                transactionRepository.updateTransaction(tx.copy(status = TransactionStatus.CANCELLED))
                _lastTransactionStatus.value = TransactionStatus.CANCELLED
            }
        }
        _sessionState.value = PaymentSessionState.IDLE
        activeTransactionId = null
        _awaitingOutcomeTxId.value = null
        dismissUssdOverlay()
        cleanupCall1UiAndAudio()
        notificationGuide.cancelConfirmPaymentNotification()
    }

    /**
     * Sets status to UNKNOWN (e.g. user chose "Not sure" or dismissed the USSD sheet).
     */
    fun confirmUssdUnknown(transactionId: Long) {
        markUssdPrompted(transactionId)
        scope.launch(Dispatchers.IO) {
            val tx = transactionRepository.getTransactionById(transactionId)
            if (tx != null && tx.status == TransactionStatus.PENDING) {
                transactionRepository.updateTransaction(tx.copy(status = TransactionStatus.UNKNOWN))
                _lastTransactionStatus.value = TransactionStatus.UNKNOWN
            }
        }
        _sessionState.value = PaymentSessionState.IDLE
        activeTransactionId = null
        _awaitingOutcomeTxId.value = null
        dismissUssdOverlay()
        cleanupCall1UiAndAudio()
        notificationGuide.cancelConfirmPaymentNotification()
    }

    fun dismissUssdOverlay() {
        ussdOverlayTimeoutJob?.cancel()
        ussdOverlayTimeoutJob = null
        ussdOverlayManager.removeOverlay()
    }

    fun cancelUssdSession() {
        _sessionState.value = PaymentSessionState.CANCELLED
        _lastTransactionStatus.value = TransactionStatus.CANCELLED
        dismissUssdOverlay()
        notificationGuide.cancelConfirmPaymentNotification()

        val txId = activeTransactionId
        if (txId != null) {
            markUssdPrompted(txId)
            scope.launch(Dispatchers.IO) {
                val tx = transactionRepository.getTransactionById(txId)
                if (tx != null && tx.status == TransactionStatus.PENDING) {
                    transactionRepository.updateTransaction(tx.copy(status = TransactionStatus.CANCELLED))
                }
            }
        }
        _sessionState.value = PaymentSessionState.IDLE
        activeTransactionId = null
        _awaitingOutcomeTxId.value = null
    }

    /**
     * Called when MainActivity is resumed.
     * - Dismisses USSD overlay if at least 3 seconds elapsed.
     * - Marks PENDING rows older than 30 minutes as UNKNOWN.
     */
    fun onAppResume() {
        if (_activeRail.value == PaymentRailType.USSD) {
            val elapsed = System.currentTimeMillis() - ussdDialStartTime
            if (elapsed >= USSD_MIN_RESUME_DELAY_MS) {
                dismissUssdOverlay()
            }
        }

        scope.launch(Dispatchers.IO) {
            val cutoff = System.currentTimeMillis() - USSD_ANSWER_TIMEOUT_MS
            val marked = transactionRepository.markStalePendingAsUnknown(cutoff)
            if (marked > 0 && activeTransactionId != null) {
                val activeTx = transactionRepository.getTransactionById(activeTransactionId!!)
                if (activeTx == null || activeTx.status != TransactionStatus.PENDING) {
                    activeTransactionId = null
                    _sessionState.value = PaymentSessionState.IDLE
                    notificationGuide.cancelConfirmPaymentNotification()
                }
            }
        }
    }

    /**
     * Called right before opening the dialer for an IVR payment.
     * Shows the overlay immediately (if permitted) and posts the confirm notification.
     */
    fun startDialing(
        transactionId: Long,
        instructionText: String = DialIntentBuilder.buildPreDialPrompt(PreDialPromptKind.IVR).message,
    ) {
        if (_sessionState.value == PaymentSessionState.DIALING || _sessionState.value == PaymentSessionState.IN_CALL_1) {
            return
        }

        _activeRail.value = PaymentRailType.IVR
        activeTransactionId = transactionId
        _awaitingOutcomeTxId.value = transactionId
        overlayCancelHandledForTxId = null
        currentIvrInstruction = instructionText
        _sessionState.value = PaymentSessionState.DIALING
        _lastTransactionStatus.value = TransactionStatus.PENDING
        call1StartTime = 0L

        val canOverlay = Settings.canDrawOverlays(context)
        scope.launch {
            volumeController.lowerVoiceCallVolume()
            if (canOverlay) {
                inCallOverlayManager.showOverlay(
                    instructionText = instructionText,
                    onDismissOnly = { inCallOverlayManager.removeOverlay() },
                    onCancelPayment = { cancelActiveIvrPaymentFromOverlay() },
                )
            }
            notificationGuide.showConfirmPaymentNotification(
                instructionText = if (!canOverlay) instructionText else null
            )
        }

        dialingTimeoutJob?.cancel()
        dialingTimeoutJob = scope.launch {
            delay(DIALING_TIMEOUT_MS)
            if (_sessionState.value == PaymentSessionState.DIALING) {
                cancelPaymentSession()
            }
        }
    }

    /**
     * Fallback called when the app goes into the background right after initiating dialing.
     * Allowed only for IVR calls (guarded by allowsCallOverlayAndVolume).
     */
    fun onAppBackgroundedAfterDial() {
        if (!allowsCallOverlayAndVolume(_activeRail.value)) {
            return
        }
        if (_sessionState.value == PaymentSessionState.DIALING) {
            transitionToInCall1()
        }
    }

    private fun transitionToInCall1() {
        if (!allowsCallOverlayAndVolume(_activeRail.value)) {
            return
        }
        if (_sessionState.value == PaymentSessionState.IN_CALL_1) return

        dialingTimeoutJob?.cancel()
        dialingTimeoutJob = null

        _sessionState.value = PaymentSessionState.IN_CALL_1
        call1StartTime = System.currentTimeMillis()

        scope.launch {
            volumeController.lowerVoiceCallVolume()
            if (Settings.canDrawOverlays(context)) {
                inCallOverlayManager.showOverlay(
                    instructionText = currentIvrInstruction,
                    onDismissOnly = { inCallOverlayManager.removeOverlay() },
                    onCancelPayment = { cancelActiveIvrPaymentFromOverlay() },
                )
            }
        }

        call1WatchdogJob?.cancel()
        call1WatchdogJob = scope.launch {
            delay(CALL_1_WATCHDOG_MS)
            if (_sessionState.value == PaymentSessionState.IN_CALL_1) {
                _sessionState.value = PaymentSessionState.IDLE
                cleanupCall1UiAndAudio()
            }
        }
    }

    private suspend fun handleTelephonyState(telephonyState: AppCallState) {
        if (!allowsCallOverlayAndVolume(_activeRail.value)) {
            return
        }

        when (_sessionState.value) {
            PaymentSessionState.DIALING -> {
                if (telephonyState == AppCallState.OFFHOOK) {
                    transitionToInCall1()
                }
            }

            PaymentSessionState.IN_CALL_1 -> {
                if (telephonyState == AppCallState.IDLE) {
                    val durationMs = if (call1StartTime > 0) System.currentTimeMillis() - call1StartTime else 0L
                    try {
                        if (durationMs < 5_000L) {
                            cancelPaymentSession()
                        } else {
                            _sessionState.value = PaymentSessionState.IDLE
                        }
                    } finally {
                        cleanupCall1UiAndAudio()
                    }
                }
            }

            PaymentSessionState.CANCELLED,
            PaymentSessionState.IDLE -> {
                // No action
            }
        }
    }

    /**
     * Triggered once when the user taps "Cancel payment" on the in-call overlay.
     * Order:
     * 1. If transaction row is still PENDING, set status to FAILED and clear awaiting-outcome state.
     * 2. End call via TelecomManager.endCall() if ANSWER_PHONE_CALLS is granted; else toast.
     * 3. Remove overlay, unregister call-state listener for this session, restore volume.
     * 4. Cancel "Payment to confirm" notification and suppress outcome sheet.
     */
    fun cancelActiveIvrPaymentFromOverlay() {
        val txId = activeTransactionId ?: return
        if (overlayCancelHandledForTxId == txId) return
        overlayCancelHandledForTxId = txId

        // 1. Update PENDING row to FAILED and clear awaiting-outcome state
        markUssdPrompted(txId)
        _awaitingOutcomeTxId.value = null
        _sessionState.value = PaymentSessionState.CANCELLED
        _lastTransactionStatus.value = TransactionStatus.FAILED
        activeTransactionId = null

        scope.launch(Dispatchers.IO) {
            val tx = transactionRepository.getTransactionById(txId)
            val failed = cancelPendingTransaction(tx)
            if (failed != null) {
                transactionRepository.updateTransaction(failed)
            }
        }

        // 2. End call if ANSWER_PHONE_CALLS is granted; else skip and show toast
        val hasAnswerPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ANSWER_PHONE_CALLS
        ) == PackageManager.PERMISSION_GRANTED
        if (hasAnswerPerm) {
            try {
                val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                @Suppress("DEPRECATION")
                telecom?.endCall()
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        } else {
            Toast.makeText(context, "Please end the call yourself", Toast.LENGTH_SHORT).show()
        }

        // 3. Remove overlay, unregister listener, restore volume
        dialingTimeoutJob?.cancel()
        dialingTimeoutJob = null
        call1WatchdogJob?.cancel()
        call1WatchdogJob = null
        inCallOverlayManager.removeOverlay()
        callStateCoordinator.stopListening()
        volumeController.restoreVoiceCallVolume()

        // 4. Cancel confirmation notification (outcome sheet already suppressed via markUssdPrompted)
        notificationGuide.cancelConfirmPaymentNotification()
    }

    fun cancelPaymentSession() {
        try {
            _sessionState.value = PaymentSessionState.CANCELLED
            _lastTransactionStatus.value = TransactionStatus.CANCELLED
            notificationGuide.cancelConfirmPaymentNotification()

            val txId = activeTransactionId
            if (txId != null) {
                scope.launch(Dispatchers.IO) {
                    val tx = transactionRepository.getTransactionById(txId)
                    if (tx != null && tx.status == TransactionStatus.PENDING) {
                        transactionRepository.updateTransaction(tx.copy(status = TransactionStatus.CANCELLED))
                    }
                }
            }
            activeTransactionId = null
            _awaitingOutcomeTxId.value = null
        } finally {
            cleanupCall1UiAndAudio()
        }
    }

    private fun cleanupCall1UiAndAudio() {
        dialingTimeoutJob?.cancel()
        dialingTimeoutJob = null
        call1WatchdogJob?.cancel()
        call1WatchdogJob = null

        volumeController.restoreVoiceCallVolume()

        scope.launch {
            try {
                inCallOverlayManager.removeOverlay()
            } catch (_: Exception) {
            }
        }
    }

    fun resetSession() {
        _sessionState.value = PaymentSessionState.IDLE
        activeTransactionId = null
        _awaitingOutcomeTxId.value = null
        overlayCancelHandledForTxId = null
        call1StartTime = 0L
        cleanupCall1UiAndAudio()
        dismissUssdOverlay()
        notificationGuide.cancelConfirmPaymentNotification()
    }
}
