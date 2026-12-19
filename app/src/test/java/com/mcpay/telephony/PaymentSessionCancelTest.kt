package com.mcpay.telephony

import com.mcpay.data.db.Transaction
import com.mcpay.data.db.TransactionDirection
import com.mcpay.data.db.TransactionRail
import com.mcpay.data.db.TransactionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentSessionCancelTest {

    private fun sampleTx(status: TransactionStatus) = Transaction(
        id = 10L,
        direction = TransactionDirection.SENT,
        rail = TransactionRail.IVR,
        carrier = "Airtel",
        payeeKey = "9876543210",
        payeePhone = "9876543210",
        amountPaise = 10000L,
        status = status,
        timestamp = 1_000_000L,
    )

    @Test
    fun cancelPendingTransaction_setsFailed_andIsIdempotent() {
        val pending = sampleTx(TransactionStatus.PENDING)
        val failed = PaymentSessionManager.cancelPendingTransaction(pending)
        assertEquals(TransactionStatus.FAILED, failed?.status)

        // Second cancel on the FAILED row does nothing
        assertNull(PaymentSessionManager.cancelPendingTransaction(failed))
    }

    @Test
    fun shouldTriggerOutcomeSheet_isFalseAfterCancel_andTrueOnlyForPendingUncancelled() {
        val pending = sampleTx(TransactionStatus.PENDING)

        assertTrue(
            PaymentSessionManager.shouldTriggerOutcomeSheet(
                tx = pending,
                promptedIds = emptySet(),
                cancelledTxId = null,
                sessionState = PaymentSessionState.IDLE,
            )
        )

        // Immediately after cancel (before DB row update finishes, or with CANCELLED state / promptedId)
        assertFalse(
            PaymentSessionManager.shouldTriggerOutcomeSheet(
                tx = pending,
                promptedIds = setOf(pending.id),
                cancelledTxId = pending.id,
                sessionState = PaymentSessionState.CANCELLED,
            )
        )

        // Even if session state later resets, cancelledTxId or FAILED status blocks outcome sheet
        val failed = PaymentSessionManager.cancelPendingTransaction(pending)
        assertFalse(
            PaymentSessionManager.shouldTriggerOutcomeSheet(
                tx = failed,
                promptedIds = emptySet(),
                cancelledTxId = null,
                sessionState = PaymentSessionState.IDLE,
            )
        )
    }

    @Test
    fun cancelPendingTransaction_doesNotTouchSuccessUnknownCancelledOrNull() {
        assertNull(PaymentSessionManager.cancelPendingTransaction(sampleTx(TransactionStatus.SUCCESS)))
        assertNull(PaymentSessionManager.cancelPendingTransaction(sampleTx(TransactionStatus.UNKNOWN)))
        assertNull(PaymentSessionManager.cancelPendingTransaction(sampleTx(TransactionStatus.CANCELLED)))
        assertNull(PaymentSessionManager.cancelPendingTransaction(null))
    }
}
