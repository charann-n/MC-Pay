package com.mcpay.ui.history

import android.content.Context
import com.mcpay.data.db.Transaction
import com.mcpay.data.db.TransactionRail
import com.mcpay.data.db.TransactionStatus
import com.mcpay.data.repository.TransactionRepository
import com.mcpay.domain.AmountCheck
import com.mcpay.domain.ContactFunnelLogic
import com.mcpay.domain.HistoryLogic
import com.mcpay.domain.PayFunnelReducers
import com.mcpay.domain.UssdOutcomeInput
import com.mcpay.domain.UssdOutcomeResolver
import com.mcpay.domain.UssdUserAction
import com.mcpay.domain.validatePaymentAmount
import com.mcpay.telephony.NotificationGuide
import com.mcpay.telephony.PaymentSessionManager
import com.mcpay.util.ContactUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.ZoneId

/**
 * Abstraction over Room repository, session manager, and notifications for [PaymentDetailController].
 * Allows full JVM unit testing without Android Context.
 */
interface PaymentDetailGateway {
    fun getTransactionByIdFlow(id: Long): Flow<Transaction?>
    fun isFavouriteFlow(payeeKey: String): Flow<Boolean>
    fun getTransactionsByKeyFlow(payeeKey: String): Flow<List<Transaction>>
    suspend fun addFavourite(payeeKey: String)
    suspend fun removeFavourite(payeeKey: String)
    suspend fun updateTransaction(tx: Transaction)
    fun markUssdPrompted(transactionId: Long)
    fun showSuccessResultNotification(tx: Transaction, displayName: String)
}

class AndroidPaymentDetailGateway(
    private val repository: TransactionRepository,
    private val sessionManager: PaymentSessionManager?,
    private val notificationGuide: NotificationGuide?,
) : PaymentDetailGateway {
    override fun getTransactionByIdFlow(id: Long): Flow<Transaction?> =
        repository.getTransactionByIdFlow(id)

    override fun isFavouriteFlow(payeeKey: String): Flow<Boolean> =
        repository.isFavouriteFlow(payeeKey)

    override fun getTransactionsByKeyFlow(payeeKey: String): Flow<List<Transaction>> =
        repository.getTransactionsByKeyFlow(payeeKey)

    override suspend fun addFavourite(payeeKey: String) {
        repository.addFavourite(payeeKey)
    }

    override suspend fun removeFavourite(payeeKey: String) {
        repository.removeFavourite(payeeKey)
    }

    override suspend fun updateTransaction(tx: Transaction) {
        repository.updateTransaction(tx)
    }

    override fun markUssdPrompted(transactionId: Long) {
        sessionManager?.markUssdPrompted(transactionId)
    }

    override fun showSuccessResultNotification(tx: Transaction, displayName: String) {
        notificationGuide?.cancelConfirmPaymentNotification()
    }
}

data class PaymentDetailUiState(
    val isLoaded: Boolean = false,
    val transaction: Transaction? = null,
    val amountText: String = "",
    val isAmountUnknown: Boolean = false,
    val status: TransactionStatus = TransactionStatus.UNKNOWN,
    val recipientName: String = "",
    val phoneDisplay: String? = null,
    val upiIdDisplay: String? = null,
    val dateText: String = "",
    val timeText: String = "",
    val referenceDisplay: String? = null,
    val methodLabel: String = "",
    val isFavourite: Boolean = false,
    val samePersonCount: Int = 0,
    val showUssdConfirmedNote: Boolean = false,
    val canShowResolveLater: Boolean = false,
    val showAmountSheet: Boolean = false,
    val sheetAmountText: String = "",
    val sheetCapHit: Boolean = false,
) {
    val sheetAmountRupees: Long get() = sheetAmountText.toLongOrNull() ?: 0L
    val canSaveSheetAmount: Boolean get() = validatePaymentAmount(sheetAmountRupees) == AmountCheck.Valid
}

/**
 * Non-visual controller for NoirPaymentDetailScreen (U6.2).
 * Contains zero Compose dependencies. Never reads or exposes SMS text or hash.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PaymentDetailController(
    private val transactionId: Long,
    private val gateway: PaymentDetailGateway,
    private val nameResolver: (Transaction) -> String,
    private val scope: CoroutineScope,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    private val zoneProvider: () -> ZoneId = { ZoneId.systemDefault() },
) {

    constructor(
        transactionId: Long,
        context: Context,
        repository: TransactionRepository,
        sessionManager: PaymentSessionManager?,
        notificationGuide: NotificationGuide?,
        scope: CoroutineScope,
    ) : this(
        transactionId = transactionId,
        gateway = AndroidPaymentDetailGateway(repository, sessionManager, notificationGuide),
        nameResolver = { tx ->
            ContactUtils.resolveDisplayName(context, tx.payeeKey, tx.payeeName, tx.payeePhone)
        },
        scope = scope,
    )

    private val _uiState = MutableStateFlow(PaymentDetailUiState())
    val uiState: StateFlow<PaymentDetailUiState> = _uiState.asStateFlow()

    private var alreadyResolvedLater = false

    init {
        val txFlow = gateway.getTransactionByIdFlow(transactionId)
        val combinedFlow = txFlow.flatMapLatest { tx ->
            if (tx == null) {
                flowOf(Triple<Transaction?, Boolean, Int>(null, false, 0))
            } else {
                combine(
                    gateway.isFavouriteFlow(tx.payeeKey),
                    gateway.getTransactionsByKeyFlow(tx.payeeKey),
                ) { isFav, personTxs ->
                    Triple(tx, isFav, personTxs.size)
                }
            }
        }

        scope.launch {
            combinedFlow.collect { (tx, isFav, personCount) ->
                updateStateFromTransaction(tx, isFav, personCount)
            }
        }
    }

    private fun updateStateFromTransaction(
        tx: Transaction?,
        isFav: Boolean,
        personCount: Int,
    ) {
        if (tx == null) {
            _uiState.update {
                it.copy(
                    isLoaded = true,
                    transaction = null,
                )
            }
            return
        }

        val zone = zoneProvider()
        val nowMs = nowProvider()
        val elapsedSinceDial = (nowMs - tx.timestamp).coerceAtLeast(0L)

        val amountText = HistoryLogic.formatHistoryAmount(tx.amountPaise)
        val isUnknown = tx.amountPaise == null || tx.amountPaise <= 0L
        val recipient = nameResolver(tx)

        val rawPhone = tx.payeePhone ?: tx.payeeKey.takeIf { ContactFunnelLogic.normalizeIndianMobile(it) != null }
        val normalizedPhone = rawPhone?.let { ContactFunnelLogic.normalizeIndianMobile(it) ?: it }
        val phoneDisplay = normalizedPhone?.let {
            if (it.length == 10 && it.all { ch -> ch.isDigit() }) {
                "${it.substring(0, 5)} ${it.substring(5)}"
            } else it
        }

        val upiIdDisplay = when {
            !tx.payeeUpiId.isNullOrBlank() -> tx.payeeUpiId
            tx.payeeKey.contains('@') -> tx.payeeKey
            else -> null
        }

        val methodLabel = when (tx.rail) {
            TransactionRail.IVR -> "Call (IVR)"
            TransactionRail.USSD -> "USSD"
        }

        val showConfirmedNote = tx.rail == TransactionRail.USSD && tx.status == TransactionStatus.SUCCESS
        val canResolve = UssdOutcomeResolver.canShowResolveLater(
            rail = tx.rail,
            currentStatus = tx.status,
            elapsedSinceDialMs = elapsedSinceDial,
            alreadyResolvedLater = alreadyResolvedLater,
        )

        _uiState.update { current ->
            current.copy(
                isLoaded = true,
                transaction = tx,
                amountText = amountText,
                isAmountUnknown = isUnknown,
                status = tx.status,
                recipientName = recipient,
                phoneDisplay = phoneDisplay,
                upiIdDisplay = upiIdDisplay,
                dateText = HistoryLogic.formatDetailDate(tx.timestamp, zone),
                timeText = HistoryLogic.formatTimeCaps(tx.timestamp, zone),
                referenceDisplay = tx.bankRefNo?.takeIf { it.isNotBlank() },
                methodLabel = methodLabel,
                isFavourite = isFav,
                samePersonCount = personCount,
                showUssdConfirmedNote = showConfirmedNote,
                canShowResolveLater = canResolve,
            )
        }
    }

    fun toggleFavourite() {
        val current = _uiState.value
        val key = current.transaction?.payeeKey ?: return
        scope.launch {
            if (current.isFavourite) {
                gateway.removeFavourite(key)
            } else {
                gateway.addFavourite(key)
            }
        }
    }

    fun onResolveYesClicked() {
        val current = _uiState.value
        val tx = current.transaction ?: return
        if (!current.canShowResolveLater) return

        val remembered = tx.amountPaise ?: tx.expectedAmountPaise
        if (remembered != null && remembered > 0L) {
            applyResolveOutcome(UssdUserAction.ResolveLaterYes(remembered / 100L))
        } else {
            _uiState.update {
                it.copy(
                    showAmountSheet = true,
                    sheetAmountText = "",
                    sheetCapHit = false,
                )
            }
        }
    }

    fun onResolveNoClicked() {
        val current = _uiState.value
        if (!current.canShowResolveLater) return
        applyResolveOutcome(UssdUserAction.ResolveLaterNo)
    }

    fun onSheetDigit(digit: Char) {
        _uiState.update { current ->
            val res = PayFunnelReducers.onAmountDigitChecked(current.sheetAmountText, digit)
            current.copy(
                sheetAmountText = res.value,
                sheetCapHit = res.capHit,
            )
        }
    }

    fun onSheetBackspace() {
        _uiState.update { current ->
            current.copy(
                sheetAmountText = PayFunnelReducers.onAmountBackspace(current.sheetAmountText),
                sheetCapHit = false,
            )
        }
    }

    fun clearSheetCapHit() {
        _uiState.update { it.copy(sheetCapHit = false) }
    }

    fun onSaveSheetAmount() {
        val current = _uiState.value
        val rupees = current.sheetAmountRupees
        if (validatePaymentAmount(rupees) != AmountCheck.Valid) return
        _uiState.update { it.copy(showAmountSheet = false) }
        applyResolveOutcome(UssdUserAction.ResolveLaterYes(rupees))
    }

    fun onSaveEnteredAmount(rupees: Long) {
        if (validatePaymentAmount(rupees) != AmountCheck.Valid) return
        _uiState.update { it.copy(showAmountSheet = false) }
        applyResolveOutcome(UssdUserAction.ResolveLaterYes(rupees))
    }

    fun onSkipSheetAmount() {
        _uiState.update { it.copy(showAmountSheet = false) }
        applyResolveOutcome(UssdUserAction.ResolveLaterYes(null))
    }

    fun onDismissSheetAmount() {
        onSkipSheetAmount()
    }

    private fun applyResolveOutcome(action: UssdUserAction) {
        val current = _uiState.value
        val tx = current.transaction ?: return
        val elapsed = (nowProvider() - tx.timestamp).coerceAtLeast(0L)

        val input = UssdOutcomeInput(
            rail = tx.rail,
            currentStatus = tx.status,
            elapsedSinceDialMs = elapsed,
            alreadyResolvedLater = alreadyResolvedLater,
            existingAmountPaise = tx.amountPaise,
        )
        val outcome = UssdOutcomeResolver.resolveUssdOutcome(input, action)
        if (!outcome.markResolvedLater) return

        alreadyResolvedLater = true
        gateway.markUssdPrompted(tx.id)

        val updated = tx.copy(
            status = outcome.newStatus,
            amountPaise = outcome.newAmountPaise,
        )

        // Optimistically update local state for immediate one-time UI dismissal
        updateStateFromTransaction(updated, current.isFavourite, current.samePersonCount)

        scope.launch {
            gateway.updateTransaction(updated)
            if (updated.status == TransactionStatus.SUCCESS) {
                gateway.showSuccessResultNotification(updated, current.recipientName)
            }
        }
    }
}
