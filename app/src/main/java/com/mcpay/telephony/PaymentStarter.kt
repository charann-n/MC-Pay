package com.mcpay.telephony

import com.mcpay.data.db.Transaction
import com.mcpay.data.db.TransactionDirection
import com.mcpay.data.db.TransactionRail
import com.mcpay.data.db.TransactionStatus
import com.mcpay.data.repository.TransactionRepository
import com.mcpay.domain.AmountCheck
import com.mcpay.domain.DialIntentBuilder
import com.mcpay.domain.IvrDialStringBuilder
import com.mcpay.domain.MAX_PAYMENT_RUPEES
import com.mcpay.domain.PreDialPromptKind
import com.mcpay.domain.formatIndianNumber
import com.mcpay.domain.validatePaymentAmount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class PaymentStartResult(
    val transactionId: Long,
    val dialUri: String,
)

/**
 * Abstraction over persistence and session/call coordinators for [PaymentStarter] unit testing.
 */
interface PaymentStarterGateway {
    suspend fun insertPendingTransaction(transaction: Transaction): Long
    fun ensureListening()
    fun startDialing(transactionId: Long)
    fun startUssdSession(
        transactionId: Long,
        upiId: String,
        payeeName: String?,
        expectedAmountPaise: Long?,
        showOverlay: Boolean,
        isDirectMobile: Boolean,
    )
    fun cancelUssdSession()
}

/**
 * Shared non-UI payment starter for IVR, USSD direct-mobile, and USSD UPI-ID rails.
 * Contains no Compose or Android UI types.
 */
class PaymentStarter internal constructor(
    private val gateway: PaymentStarterGateway,
) {

    constructor(
        transactionRepository: TransactionRepository,
        paymentSessionManager: PaymentSessionManager,
        callStateCoordinator: CallStateCoordinator,
    ) : this(
        object : PaymentStarterGateway {
            override suspend fun insertPendingTransaction(transaction: Transaction): Long {
                return transactionRepository.insertTransaction(transaction)
            }

            override fun ensureListening() {
                callStateCoordinator.ensureListening()
            }

            override fun startDialing(transactionId: Long) {
                paymentSessionManager.startDialing(transactionId)
            }

            override fun startUssdSession(
                transactionId: Long,
                upiId: String,
                payeeName: String?,
                expectedAmountPaise: Long?,
                showOverlay: Boolean,
                isDirectMobile: Boolean,
            ) {
                paymentSessionManager.startUssdSession(
                    transactionId = transactionId,
                    upiId = upiId,
                    payeeName = payeeName,
                    expectedAmountPaise = expectedAmountPaise,
                    showOverlay = showOverlay,
                    isDirectMobile = isDirectMobile,
                    instructionText = DialIntentBuilder.buildPreDialPrompt(
                        if (isDirectMobile) PreDialPromptKind.USSD_DIRECT_MOBILE else PreDialPromptKind.USSD_UPI_ID
                    ).message,
                )
            }

            override fun cancelUssdSession() {
                paymentSessionManager.cancelUssdSession()
            }
        }
    )

    private fun checkAmountError(amountRupees: Long): IllegalArgumentException? {
        return when (validatePaymentAmount(amountRupees)) {
            AmountCheck.Zero -> IllegalArgumentException("Amount must be greater than 0")
            AmountCheck.TooLarge -> IllegalArgumentException(
                "Amount cannot exceed ₹${formatIndianNumber(MAX_PAYMENT_RUPEES)}"
            )
            AmountCheck.Valid -> null
        }
    }

    suspend fun startIvrPayment(
        phone: String,
        amountRupees: Long,
        payeeName: String?,
        carrier: String,
    ): Result<PaymentStartResult> {
        return try {
            checkAmountError(amountRupees)?.let { return Result.failure(it) }

            val rawCodeResult = DialIntentBuilder.buildRawIvrCode(phone, amountRupees)
            if (rawCodeResult.isFailure) {
                return Result.failure(rawCodeResult.exceptionOrNull() ?: IllegalArgumentException("Invalid IVR code"))
            }
            val rawCode = rawCodeResult.getOrThrow()
            val cleanPhone = IvrDialStringBuilder.cleanAndValidateNumber(phone).getOrThrow()

            // Ensure call listener is registered
            gateway.ensureListening()

            val amountPaise = amountRupees * 100L

            // 1. Insert PENDING row in Room BEFORE dialing
            val newTx = Transaction(
                direction = TransactionDirection.SENT,
                rail = TransactionRail.IVR,
                carrier = carrier,
                payeeKey = cleanPhone,
                payeePhone = cleanPhone,
                payeeName = payeeName,
                amountPaise = amountPaise,
                status = TransactionStatus.PENDING,
                timestamp = System.currentTimeMillis()
            )
            val txId = gateway.insertPendingTransaction(newTx)

            // 2. Start dialing in PaymentSessionManager (shows overlay + confirm notification)
            gateway.startDialing(txId)

            Result.success(PaymentStartResult(txId, rawCode))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun startUssdDirectMobilePayment(
        phone: String,
        amountRupees: Long,
        payeeName: String?,
        carrier: String,
    ): Result<PaymentStartResult> {
        return try {
            checkAmountError(amountRupees)?.let { return Result.failure(it) }

            val rawCodeResult = DialIntentBuilder.buildRawUssdDirectMobileCode(phone, amountRupees)
            if (rawCodeResult.isFailure) {
                return Result.failure(rawCodeResult.exceptionOrNull() ?: IllegalArgumentException("Invalid USSD code"))
            }
            val rawCode = rawCodeResult.getOrThrow()
            val cleanPhone = IvrDialStringBuilder.cleanAndValidateNumber(phone).getOrThrow()
            val amountPaise = amountRupees * 100L

            // 1. Insert PENDING row in Room BEFORE dialing
            val pendingTx = Transaction(
                direction = TransactionDirection.SENT,
                rail = TransactionRail.USSD,
                carrier = carrier,
                payeeKey = cleanPhone,
                payeePhone = cleanPhone,
                payeeName = payeeName,
                amountPaise = amountPaise,
                expectedAmountPaise = amountPaise,
                status = TransactionStatus.PENDING,
                timestamp = System.currentTimeMillis()
            )
            val txId = gateway.insertPendingTransaction(pendingTx)

            // 2. Start USSD session (shows overlay right after dialer launches + confirm notification)
            gateway.startUssdSession(
                transactionId = txId,
                upiId = cleanPhone,
                payeeName = payeeName,
                expectedAmountPaise = amountPaise,
                showOverlay = true,
                isDirectMobile = true,
            )

            Result.success(PaymentStartResult(txId, rawCode))
        } catch (e: Exception) {
            gateway.cancelUssdSession()
            Result.failure(e)
        }
    }

    suspend fun startUssdUpiIdPayment(
        upiId: String,
        payeeName: String?,
        amountRupees: Long,
        expectedAmountPaise: Long? = null,
        carrier: String,
    ): Result<PaymentStartResult> {
        return try {
            val cleanUpiId = upiId.trim()
            if (!cleanUpiId.contains('@') || cleanUpiId.length < 3) {
                return Result.failure(IllegalArgumentException("Invalid UPI ID format."))
            }
            checkAmountError(amountRupees)?.let { return Result.failure(it) }

            val amountPaise = amountRupees * 100L
            val phonePart = com.mcpay.domain.RailCompatibilityGate.extractPhoneNumberFromUpiId(cleanUpiId)

            // 1. Insert PENDING row in Room BEFORE dialing
            val pendingTx = Transaction(
                direction = TransactionDirection.SENT,
                rail = TransactionRail.USSD,
                carrier = carrier,
                payeeKey = cleanUpiId.lowercase(),
                payeeUpiId = cleanUpiId,
                payeePhone = phonePart,
                payeeName = payeeName,
                amountPaise = amountPaise,
                expectedAmountPaise = expectedAmountPaise ?: amountPaise,
                status = TransactionStatus.PENDING,
                timestamp = System.currentTimeMillis()
            )
            val txId = gateway.insertPendingTransaction(pendingTx)

            // 2. Start USSD session with compact overlay and confirm notification
            gateway.startUssdSession(
                transactionId = txId,
                upiId = cleanUpiId,
                payeeName = payeeName,
                expectedAmountPaise = amountPaise,
                showOverlay = true,
                isDirectMobile = false,
            )

            // 3. Raw USSD code *99*1*3#
            val rawCode = DialIntentBuilder.RAW_USSD_SEND_TO_UPI_ID

            Result.success(PaymentStartResult(txId, rawCode))
        } catch (e: Exception) {
            gateway.cancelUssdSession()
            Result.failure(e)
        }
    }
}
