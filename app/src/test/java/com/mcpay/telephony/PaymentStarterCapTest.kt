package com.mcpay.telephony

import com.mcpay.data.db.Transaction
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentStarterCapTest {

    private class FakePaymentStarterGateway : PaymentStarterGateway {
        val insertedTransactions = mutableListOf<Transaction>()
        var listenCount = 0
        var dialingStartedCount = 0
        var ussdStartedCount = 0
        var ussdCancelledCount = 0

        override suspend fun insertPendingTransaction(transaction: Transaction): Long {
            insertedTransactions.add(transaction)
            return insertedTransactions.size.toLong()
        }

        override fun ensureListening() {
            listenCount++
        }

        override fun startDialing(transactionId: Long) {
            dialingStartedCount++
        }

        override fun startUssdSession(
            transactionId: Long,
            upiId: String,
            payeeName: String?,
            expectedAmountPaise: Long?,
            showOverlay: Boolean,
            isDirectMobile: Boolean,
        ) {
            ussdStartedCount++
        }

        override fun cancelUssdSession() {
            ussdCancelledCount++
        }
    }

    @Test
    fun startIvrPayment_rejectsZeroAnd10001_withNoDialOrDbRow() = runBlocking {
        val gateway = FakePaymentStarterGateway()
        val starter = PaymentStarter(gateway)

        val zeroResult = starter.startIvrPayment("9876543210", 0L, "Alice", "Airtel")
        assertTrue(zeroResult.isFailure)
        assertEquals(0, gateway.insertedTransactions.size)
        assertEquals(0, gateway.dialingStartedCount)

        val overCapResult = starter.startIvrPayment("9876543210", 10_001L, "Alice", "Airtel")
        assertTrue(overCapResult.isFailure)
        assertEquals(0, gateway.insertedTransactions.size)
        assertEquals(0, gateway.dialingStartedCount)
    }

    @Test
    fun startUssdDirectMobilePayment_rejectsZeroAnd10001_withNoDialOrDbRow() = runBlocking {
        val gateway = FakePaymentStarterGateway()
        val starter = PaymentStarter(gateway)

        val zeroResult = starter.startUssdDirectMobilePayment("9876543210", 0L, "Alice", "Airtel")
        assertTrue(zeroResult.isFailure)
        assertEquals(0, gateway.insertedTransactions.size)
        assertEquals(0, gateway.ussdStartedCount)

        val overCapResult = starter.startUssdDirectMobilePayment("9876543210", 10_001L, "Alice", "Airtel")
        assertTrue(overCapResult.isFailure)
        assertEquals(0, gateway.insertedTransactions.size)
        assertEquals(0, gateway.ussdStartedCount)
    }

    @Test
    fun startUssdUpiIdPayment_rejectsZeroAnd10001_withNoDialOrDbRow() = runBlocking {
        val gateway = FakePaymentStarterGateway()
        val starter = PaymentStarter(gateway)

        val zeroResult = starter.startUssdUpiIdPayment("merchant@icici", "Shop", 0L, null, "Airtel")
        assertTrue(zeroResult.isFailure)
        assertEquals(0, gateway.insertedTransactions.size)
        assertEquals(0, gateway.ussdStartedCount)

        val overCapResult = starter.startUssdUpiIdPayment("merchant@icici", "Shop", 10_001L, null, "Airtel")
        assertTrue(overCapResult.isFailure)
        assertEquals(0, gateway.insertedTransactions.size)
        assertEquals(0, gateway.ussdStartedCount)
    }

    @Test
    fun allStarters_accept10000Rupees() = runBlocking {
        val gateway = FakePaymentStarterGateway()
        val starter = PaymentStarter(gateway)

        val ivrOk = starter.startIvrPayment("9876543210", 10_000L, "Alice", "Airtel")
        assertTrue(ivrOk.isSuccess)
        assertNotNull(ivrOk.getOrNull()?.dialUri)

        val ussdDirectOk = starter.startUssdDirectMobilePayment("9876543210", 10_000L, "Alice", "Airtel")
        assertTrue(ussdDirectOk.isSuccess)

        val ussdUpiOk = starter.startUssdUpiIdPayment("merchant@icici", "Shop", 10_000L, null, "Airtel")
        assertTrue(ussdUpiOk.isSuccess)

        assertEquals(3, gateway.insertedTransactions.size)
    }
}
