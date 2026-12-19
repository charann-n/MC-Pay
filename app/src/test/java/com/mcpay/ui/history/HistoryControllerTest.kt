package com.mcpay.ui.history

import com.mcpay.data.db.Transaction
import com.mcpay.data.db.TransactionDirection
import com.mcpay.data.db.TransactionRail
import com.mcpay.data.db.TransactionStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class HistoryControllerTest {

    private var testScope: CoroutineScope? = null

    @After
    fun tearDown() {
        testScope?.cancel()
    }

    private val zone = ZoneId.of("Asia/Kolkata")
    private val nowMs = ZonedDateTime.of(2026, 11, 11, 15, 0, 0, 0, zone).toInstant().toEpochMilli()

    private fun createController(txs: List<Transaction>): HistoryController {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        testScope = scope
        return HistoryController(
            transactionsFlow = MutableStateFlow(txs),
            nameResolver = { it.payeeName ?: it.payeeKey },
            scope = scope,
            nowProvider = { nowMs },
            zoneProvider = { zone },
            debounceMs = 0L,
        )
    }

    private fun sampleTransactions(): List<Transaction> {
        val today = ZonedDateTime.of(2026, 11, 11, 14, 10, 0, 0, zone).toInstant().toEpochMilli()
        val yesterday = ZonedDateTime.of(2026, 11, 10, 18, 42, 0, 0, zone).toInstant().toEpochMilli()
        return listOf(
            Transaction(
                id = 1,
                direction = TransactionDirection.SENT,
                rail = TransactionRail.IVR,
                carrier = "Airtel",
                payeeKey = "9000000001",
                payeePhone = "9000000001",
                payeeName = "Riya Sharma",
                amountPaise = 45000L,
                status = TransactionStatus.SUCCESS,
                timestamp = today,
            ),
            Transaction(
                id = 2,
                direction = TransactionDirection.SENT,
                rail = TransactionRail.USSD,
                carrier = "Airtel",
                payeeKey = "meera@okaxis",
                payeeUpiId = "meera@okaxis",
                payeeName = "Meera Iyer",
                amountPaise = 120000L,
                status = TransactionStatus.SUCCESS,
                timestamp = yesterday,
            ),
        )
    }

    @Test
    fun emptyHistory_showsDefaultEmptyMessageOnBothTabs() {
        val controller = createController(emptyList())
        assertEquals("No payments yet. Your first ₹1 payment is the test.", controller.uiState.value.emptyMessage)

        controller.setTab(HistoryTab.PEOPLE)
        assertEquals("No payments yet. Your first ₹1 payment is the test.", controller.uiState.value.emptyMessage)
    }

    @Test
    fun search_filtersBothAllAndPeopleTabs_andShowsEmptyMessagesWhenUnmatched() {
        val controller = createController(sampleTransactions())

        assertEquals(2, controller.uiState.value.sections.size)
        assertEquals(2, controller.uiState.value.peopleRows.size)
        assertNull(controller.uiState.value.emptyMessage)

        // Search by amount (matches ₹1,200)
        controller.setSearchQuery("1200", immediate = true)
        assertEquals(1, controller.uiState.value.sections.size)
        assertEquals("Meera Iyer", controller.uiState.value.sections[0].items[0].displayName)
        assertEquals(1, controller.uiState.value.peopleRows.size)
        assertEquals("Meera Iyer", controller.uiState.value.peopleRows[0].displayName)

        // Switch tab retains filter
        controller.setTab(HistoryTab.PEOPLE)
        assertEquals(1, controller.uiState.value.peopleRows.size)

        // Search with no match
        controller.setSearchQuery("nonexistent", immediate = true)
        assertEquals("No people match 'nonexistent'", controller.uiState.value.emptyMessage)

        controller.setTab(HistoryTab.ALL)
        assertEquals("No payments match 'nonexistent'", controller.uiState.value.emptyMessage)

        // Reset restores all items
        controller.resetSearch()
        assertEquals(2, controller.uiState.value.sections.size)
        assertNull(controller.uiState.value.emptyMessage)
    }
}
