package com.mcpay.ui.result

import com.mcpay.data.db.Transaction
import com.mcpay.data.db.TransactionDirection
import com.mcpay.data.db.TransactionRail
import com.mcpay.data.db.TransactionStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ResultControllerTest {

    private var testScope: CoroutineScope? = null

    @After
    fun tearDown() {
        testScope?.cancel()
    }

    private val istZone: ZoneId = ZoneId.of("Asia/Kolkata")
    private val fixedNowMs: Long = ZonedDateTime.of(2026, 11, 10, 18, 0, 0, 0, istZone)
        .toInstant()
        .toEpochMilli()

    private fun sampleTx(
        status: TransactionStatus = TransactionStatus.SUCCESS,
        rail: TransactionRail = TransactionRail.IVR,
        amountPaise: Long? = 120000L,
        payeeKey: String = "9876543210",
        payeePhone: String? = "9876543210",
        payeeName: String? = null,
        payeeUpiId: String? = null,
        timestampMs: Long = ZonedDateTime.of(2026, 11, 10, 14, 10, 0, 0, istZone)
            .toInstant().toEpochMilli(),
    ): Transaction = Transaction(
        id = 42L,
        direction = TransactionDirection.SENT,
        rail = rail,
        carrier = "Airtel",
        payeeKey = payeeKey,
        payeePhone = payeePhone,
        payeeName = payeeName,
        payeeUpiId = payeeUpiId,
        amountPaise = amountPaise,
        status = status,
        timestamp = timestampMs,
    )

    @Test
    fun statusMapping_eachStatusProducesExactMarkAndTitle() {
        val sent = buildResultState(sampleTx(status = TransactionStatus.SUCCESS), "Ramesh", fixedNowMs, istZone)
        assertEquals(ResultMarkType.SENT, sent.markType)
        assertEquals("Sent", sent.titleText)
        assertEquals("Sent, ₹1,200", sent.statusAnnouncement)

        val unknown = buildResultState(sampleTx(status = TransactionStatus.UNKNOWN), "Ramesh", fixedNowMs, istZone)
        assertEquals(ResultMarkType.UNKNOWN, unknown.markType)
        assertEquals("Couldn't confirm", unknown.titleText)
        assertEquals("Couldn't confirm, ₹1,200", unknown.statusAnnouncement)

        val cancelled = buildResultState(sampleTx(status = TransactionStatus.CANCELLED), "Ramesh", fixedNowMs, istZone)
        assertEquals(ResultMarkType.CANCELLED, cancelled.markType)
        assertEquals("Cancelled", cancelled.titleText)
        assertEquals("Cancelled, ₹1,200", cancelled.statusAnnouncement)

        val pending = buildResultState(sampleTx(status = TransactionStatus.PENDING), "Ramesh", fixedNowMs, istZone)
        assertEquals(ResultMarkType.UNKNOWN, pending.markType)
        assertEquals("In progress", pending.titleText)
    }

    @Test
    fun amountFormatting_knownAndUnknownHandledCleanly() {
        val lakh = buildResultState(sampleTx(amountPaise = 15000000L), "Ramesh", fixedNowMs, istZone)
        assertEquals("₹1,50,000", lakh.amountText)
        assertFalse(lakh.isAmountUnknown)

        val paise = buildResultState(sampleTx(amountPaise = 25050L), "Ramesh", fixedNowMs, istZone)
        assertEquals("₹250.50", paise.amountText)
        assertFalse(paise.isAmountUnknown)

        val nullAmt = buildResultState(sampleTx(amountPaise = null), "Ramesh", fixedNowMs, istZone)
        assertEquals("Amount unknown", nullAmt.amountText)
        assertTrue(nullAmt.isAmountUnknown)

        val zeroAmt = buildResultState(sampleTx(amountPaise = 0L), "Ramesh", fixedNowMs, istZone)
        assertEquals("Amount unknown", zeroAmt.amountText)
        assertTrue(zeroAmt.isAmountUnknown)
    }

    @Test
    fun notesAndConfirmedFlag_differentiateUssdAndIvrAcrossStatuses() {
        val ivrSent = buildResultState(
            sampleTx(status = TransactionStatus.SUCCESS, rail = TransactionRail.IVR),
            "Ramesh", fixedNowMs, istZone
        )
        assertEquals("Confirmed by you.", ivrSent.noteText)
        assertFalse(ivrSent.isUssdConfirmedByUser)

        val ussdSent = buildResultState(
            sampleTx(status = TransactionStatus.SUCCESS, rail = TransactionRail.USSD),
            "Ramesh", fixedNowMs, istZone
        )
        assertEquals("Confirmed by you. USSD payments have no bank SMS.", ussdSent.noteText)
        assertTrue(ussdSent.isUssdConfirmedByUser)

        val ivrUnknown = buildResultState(
            sampleTx(status = TransactionStatus.UNKNOWN, rail = TransactionRail.IVR),
            "Ramesh", fixedNowMs, istZone
        )
        assertEquals(
            "Couldn't confirm. Check your bank balance.",
            ivrUnknown.noteText
        )
        assertFalse(ivrUnknown.isUssdConfirmedByUser)

        val ussdUnknown = buildResultState(
            sampleTx(status = TransactionStatus.UNKNOWN, rail = TransactionRail.USSD),
            "Ramesh", fixedNowMs, istZone
        )
        assertEquals("USSD payments have no bank SMS. Check your bank balance.", ussdUnknown.noteText)
        assertFalse(ussdUnknown.isUssdConfirmedByUser)

        val cancelled = buildResultState(
            sampleTx(status = TransactionStatus.CANCELLED, rail = TransactionRail.IVR),
            "Ramesh", fixedNowMs, istZone
        )
        assertNull(cancelled.noteText)
        assertFalse(cancelled.isUssdConfirmedByUser)
    }

    @Test
    fun nameFallbackOrder_andPayeeSecondaryDeduplication() {
        // Phone key: contact > QR payeeName > formatted phone
        val phoneTxWithQrName = sampleTx(payeeKey = "9876543210", payeeName = "QR Name")
        assertEquals("Saved Contact", resolveResultDisplayName(phoneTxWithQrName) { "Saved Contact" })
        assertEquals("QR Name", resolveResultDisplayName(phoneTxWithQrName) { null })

        val phoneTxNoName = sampleTx(payeeKey = "9876543210", payeeName = null)
        assertEquals("98765 43210", resolveResultDisplayName(phoneTxNoName) { null })

        // Secondary subtitle hidden when displayName equals formatted phone, shown when resolved name differs
        val stateUnnamed = buildResultState(phoneTxNoName, "98765 43210", fixedNowMs, istZone)
        assertNull(stateUnnamed.payeeSecondary)

        val stateNamed = buildResultState(phoneTxNoName, "Saved Contact", fixedNowMs, istZone)
        assertEquals("98765 43210", stateNamed.payeeSecondary)

        // UPI ID key: ignores phonebook lookup, uses QR name > UPI ID
        val upiTxWithQr = sampleTx(payeeKey = "chai@okaxis", payeePhone = null, payeeName = "Chai Shop", payeeUpiId = "chai@okaxis")
        assertEquals("Chai Shop", resolveResultDisplayName(upiTxWithQr) { "Ignored Contact" })
        val upiState = buildResultState(upiTxWithQr, "Chai Shop", fixedNowMs, istZone)
        assertEquals("chai@okaxis", upiState.payeeSecondary)

        val upiTxNoQr = sampleTx(payeeKey = "chai@okaxis", payeePhone = null, payeeName = null, payeeUpiId = "chai@okaxis")
        assertEquals("chai@okaxis", resolveResultDisplayName(upiTxNoQr) { null })
        val upiStateNoQr = buildResultState(upiTxNoQr, "chai@okaxis", fixedNowMs, istZone)
        assertNull(upiStateNoQr.payeeSecondary)
    }

    @Test
    fun timeLabels_formatTodayYesterdaySameYearAndPriorYear() {
        val todayTs = ZonedDateTime.of(2026, 11, 10, 14, 10, 0, 0, istZone).toInstant().toEpochMilli()
        assertEquals("TODAY, 2:10 PM", buildResultState(sampleTx(timestampMs = todayTs), "A", fixedNowMs, istZone).timeLine)

        val yesterdayTs = ZonedDateTime.of(2026, 11, 9, 9, 5, 0, 0, istZone).toInstant().toEpochMilli()
        assertEquals("YESTERDAY, 9:05 AM", buildResultState(sampleTx(timestampMs = yesterdayTs), "A", fixedNowMs, istZone).timeLine)

        val olderSameYearTs = ZonedDateTime.of(2026, 11, 3, 23, 30, 0, 0, istZone).toInstant().toEpochMilli()
        assertEquals("3 NOV, 11:30 PM", buildResultState(sampleTx(timestampMs = olderSameYearTs), "A", fixedNowMs, istZone).timeLine)

        val priorYearTs = ZonedDateTime.of(2025, 11, 3, 10, 15, 0, 0, istZone).toInstant().toEpochMilli()
        assertEquals("3 NOV 2025, 10:15 AM", buildResultState(sampleTx(timestampMs = priorYearTs), "A", fixedNowMs, istZone).timeLine)
    }

    @Test
    fun resultController_observesFlowAndUpdatesStateReactively() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        testScope = scope
        val flow = MutableStateFlow<Transaction?>(null)

        val controller = ResultController(
            transactionFlow = flow,
            nameResolver = { tx -> resolveResultDisplayName(tx) { "Ramesh" } },
            scope = scope,
            nowProvider = { fixedNowMs },
            zoneProvider = { istZone },
        )

        assertEquals(ResultUiState.Loading, controller.uiState.value)

        val unknownTx = sampleTx(status = TransactionStatus.UNKNOWN)
        flow.value = unknownTx
        delay(20)
        val firstReady = controller.uiState.value as ResultUiState.Ready
        assertEquals(ResultMarkType.UNKNOWN, firstReady.state.markType)
        assertEquals("Couldn't confirm", firstReady.state.titleText)

        // User confirmation updates the state reactively
        flow.value = unknownTx.copy(status = TransactionStatus.SUCCESS)
        delay(20)
        val updatedReady = controller.uiState.value as ResultUiState.Ready
        assertEquals(ResultMarkType.SENT, updatedReady.state.markType)
        assertEquals("Sent", updatedReady.state.titleText)
        assertEquals("Confirmed by you.", updatedReady.state.noteText)
    }
}
