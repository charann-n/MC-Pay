package com.mcpay.ui.history

import com.mcpay.data.db.Transaction
import com.mcpay.data.db.TransactionDirection
import com.mcpay.data.db.TransactionRail
import com.mcpay.data.db.TransactionStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class PaymentDetailControllerTest {

    private class FakePaymentDetailGateway(
        initialTx: Transaction,
        initialFav: Boolean = false,
        personTxsCount: Int = 2,
    ) : PaymentDetailGateway {
        val txFlow = MutableStateFlow<Transaction?>(initialTx)
        val favFlow = MutableStateFlow(initialFav)
        val personTxsFlow = MutableStateFlow(List(personTxsCount) { initialTx })
        var markedPromptedId: Long? = null
        var notifiedCount = 0

        override fun getTransactionByIdFlow(id: Long): Flow<Transaction?> = txFlow
        override fun isFavouriteFlow(payeeKey: String): Flow<Boolean> = favFlow
        override fun getTransactionsByKeyFlow(payeeKey: String): Flow<List<Transaction>> = personTxsFlow

        override suspend fun addFavourite(payeeKey: String) {
            favFlow.value = true
        }

        override suspend fun removeFavourite(payeeKey: String) {
            favFlow.value = false
        }

        override suspend fun updateTransaction(tx: Transaction) {
            txFlow.value = tx
        }

        override fun markUssdPrompted(transactionId: Long) {
            markedPromptedId = transactionId
        }

        override fun showSuccessResultNotification(tx: Transaction, displayName: String) {
            notifiedCount++
        }
    }

    private var testScope: CoroutineScope? = null

    @After
    fun tearDown() {
        testScope?.cancel()
    }

    private fun createController(
        tx: Transaction,
        gateway: FakePaymentDetailGateway,
        nowMs: Long = tx.timestamp + 10_000L,
    ): PaymentDetailController {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        testScope = scope
        return PaymentDetailController(
            transactionId = tx.id,
            gateway = gateway,
            nameResolver = { it.payeeName ?: it.payeeKey },
            scope = scope,
            nowProvider = { nowMs },
            zoneProvider = { ZoneId.of("Asia/Kolkata") },
        )
    }

    @Test
    fun loadsFieldsAndTogglesFavourite() {
        val tx = Transaction(
            id = 42,
            direction = TransactionDirection.SENT,
            rail = TransactionRail.IVR,
            carrier = "Airtel",
            payeeKey = "9000000003",
            payeePhone = "9000000003",
            payeeUpiId = null,
            payeeName = "Meera Iyer",
            amountPaise = 120000L,
            bankRefNo = "MC81177",
            status = TransactionStatus.SUCCESS,
            timestamp = 1794388920000L,
        )
        val gw = FakePaymentDetailGateway(tx, initialFav = false)
        val controller = createController(tx, gw)

        val state = controller.uiState.value
        assertEquals("₹1,200", state.amountText)
        assertEquals("Meera Iyer", state.recipientName)
        assertEquals("90000 00003", state.phoneDisplay)
        assertNull(state.upiIdDisplay)
        assertEquals("MC81177", state.referenceDisplay)
        assertEquals("Call (IVR)", state.methodLabel)
        assertFalse(state.isFavourite)
        assertFalse(state.showUssdConfirmedNote)
        assertFalse(state.canShowResolveLater)

        controller.toggleFavourite()
        assertTrue(controller.uiState.value.isFavourite)

        controller.toggleFavourite()
        assertFalse(controller.uiState.value.isFavourite)
    }

    @Test
    fun ussdUnknownWithoutAmount_opensAmountSheetEnforcesCap_andResolvesOnce() {
        val tx = Transaction(
            id = 77,
            direction = TransactionDirection.SENT,
            rail = TransactionRail.USSD,
            carrier = "Airtel",
            payeeKey = "merchant@icici",
            payeeUpiId = "merchant@icici",
            payeeName = "SuperMart",
            amountPaise = null,
            expectedAmountPaise = null,
            status = TransactionStatus.UNKNOWN,
            timestamp = 1_000_000L,
        )
        val gw = FakePaymentDetailGateway(tx)
        val controller = createController(tx, gw, nowMs = 1_020_000L)

        assertTrue(controller.uiState.value.canShowResolveLater)
        assertEquals("USSD", controller.uiState.value.methodLabel)

        // Tap YES -> opens sheet since amount is null
        controller.onResolveYesClicked()
        assertTrue(controller.uiState.value.showAmountSheet)
        assertFalse(controller.uiState.value.canSaveSheetAmount)

        // Try entering above cap: 9,9,9,9,9 -> stops at 9999 with sheetCapHit = true
        "9999".forEach { controller.onSheetDigit(it) }
        assertFalse(controller.uiState.value.sheetCapHit)
        controller.onSheetDigit('9')
        assertEquals("9999", controller.uiState.value.sheetAmountText)
        assertTrue(controller.uiState.value.sheetCapHit)

        controller.onSaveSheetAmount()
        val after = controller.uiState.value
        assertFalse(after.showAmountSheet)
        assertEquals(TransactionStatus.SUCCESS, after.status)
        assertEquals("₹9,999", after.amountText)
        assertTrue(after.showUssdConfirmedNote)
        assertFalse(after.canShowResolveLater)
        assertEquals(77L, gw.markedPromptedId)
        assertEquals(1, gw.notifiedCount)
    }

    @Test
    fun ussdResolveNo_setsCancelledOnce() {
        val tx = Transaction(
            id = 88,
            direction = TransactionDirection.SENT,
            rail = TransactionRail.USSD,
            carrier = "Airtel",
            payeeKey = "9000000001",
            payeePhone = "9000000001",
            payeeName = "Riya Sharma",
            amountPaise = 25000L,
            status = TransactionStatus.PENDING,
            timestamp = 1_000_000L,
        )
        val gw = FakePaymentDetailGateway(tx)
        val controller = createController(tx, gw, nowMs = 1_010_000L) // >= 3s elapsed

        assertTrue(controller.uiState.value.canShowResolveLater)
        controller.onResolveNoClicked()

        assertEquals(TransactionStatus.CANCELLED, controller.uiState.value.status)
        assertFalse(controller.uiState.value.canShowResolveLater)
        assertEquals(0, gw.notifiedCount)
    }

    @Test
    fun ivrUnknown_allowsResolveLaterYesOnce() {
        val tx = Transaction(
            id = 99,
            direction = TransactionDirection.SENT,
            rail = TransactionRail.IVR,
            carrier = "Airtel",
            payeeKey = "9000000001",
            payeePhone = "9000000001",
            payeeName = "Riya Sharma",
            amountPaise = 25000L,
            status = TransactionStatus.UNKNOWN,
            timestamp = 1_000_000L,
        )
        val gw = FakePaymentDetailGateway(tx)
        val controller = createController(tx, gw, nowMs = 1_060_000L)

        assertTrue(controller.uiState.value.canShowResolveLater)
        assertEquals("Call (IVR)", controller.uiState.value.methodLabel)

        controller.onResolveYesClicked()

        assertEquals(TransactionStatus.SUCCESS, controller.uiState.value.status)
        assertFalse(controller.uiState.value.canShowResolveLater)
        assertEquals(99L, gw.markedPromptedId)
        assertEquals(1, gw.notifiedCount)
    }
}
