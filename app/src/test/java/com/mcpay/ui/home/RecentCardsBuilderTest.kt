package com.mcpay.ui.home

import com.mcpay.data.db.Transaction
import com.mcpay.data.db.TransactionDirection
import com.mcpay.data.db.TransactionRail
import com.mcpay.data.db.TransactionStatus
import com.mcpay.ui.noir.NoirStatusCancelled
import com.mcpay.ui.noir.NoirStatusPending
import com.mcpay.ui.noir.NoirStatusSent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentCardsBuilderTest {

    private fun testTx(
        id: Long,
        timestamp: Long,
        amountPaise: Long? = 10000L,
        status: TransactionStatus = TransactionStatus.SUCCESS,
        payeeKey: String = "9876543210"
    ): Transaction {
        return Transaction(
            id = id,
            direction = TransactionDirection.SENT,
            rail = TransactionRail.USSD,
            carrier = "Airtel",
            payeeKey = payeeKey,
            payeePhone = payeeKey,
            amountPaise = amountPaise,
            status = status,
            timestamp = timestamp
        )
    }

    @Test
    fun emptyList_returnsEmptyList() {
        val result = RecentCardsBuilder.buildRecentCards(
            transactions = emptyList(),
            nameResolver = { "Test" }
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun fewerThanThree_returnsAllItems() {
        val input = listOf(
            testTx(id = 1, timestamp = 1000L),
            testTx(id = 2, timestamp = 2000L)
        )
        val result = RecentCardsBuilder.buildRecentCards(
            transactions = input,
            nameResolver = { "Payee ${it.id}" }
        )
        assertEquals(2, result.size)
        // Newest first
        assertEquals(2L, result[0].id)
        assertEquals(1L, result[1].id)
    }

    @Test
    fun exactlyThree_returnsThreeNewestFirst() {
        val input = listOf(
            testTx(id = 1, timestamp = 1000L),
            testTx(id = 2, timestamp = 3000L),
            testTx(id = 3, timestamp = 2000L)
        )
        val result = RecentCardsBuilder.buildRecentCards(
            transactions = input,
            nameResolver = { "Payee ${it.id}" }
        )
        assertEquals(3, result.size)
        assertEquals(2L, result[0].id) // timestamp 3000
        assertEquals(3L, result[1].id) // timestamp 2000
        assertEquals(1L, result[2].id) // timestamp 1000
    }

    @Test
    fun moreThanThree_takesOnlyThreeNewestFirst() {
        val input = listOf(
            testTx(id = 1, timestamp = 1000L),
            testTx(id = 2, timestamp = 4000L),
            testTx(id = 3, timestamp = 2000L),
            testTx(id = 4, timestamp = 5000L),
            testTx(id = 5, timestamp = 3000L)
        )
        val result = RecentCardsBuilder.buildRecentCards(
            transactions = input,
            nameResolver = { "Payee ${it.id}" }
        )
        assertEquals(3, result.size)
        assertEquals(4L, result[0].id) // 5000
        assertEquals(2L, result[1].id) // 4000
        assertEquals(5L, result[2].id) // 3000
    }

    @Test
    fun nullAmount_mapsToAmountUnknownAndTrue() {
        val input = listOf(testTx(id = 1, timestamp = 1000L, amountPaise = null))
        val result = RecentCardsBuilder.buildRecentCards(
            transactions = input,
            nameResolver = { "Payee" }
        )
        assertEquals("Amount unknown", result[0].amountText)
        assertTrue(result[0].isAmountUnknown)
    }

    @Test
    fun zeroAmount_mapsToAmountUnknownAndTrue() {
        val input = listOf(testTx(id = 1, timestamp = 1000L, amountPaise = 0L))
        val result = RecentCardsBuilder.buildRecentCards(
            transactions = input,
            nameResolver = { "Payee" }
        )
        assertEquals("Amount unknown", result[0].amountText)
        assertTrue(result[0].isAmountUnknown)
    }

    @Test
    fun positiveAmount_mapsToFormattedRupeesAndFalse() {
        val input = listOf(testTx(id = 1, timestamp = 1000L, amountPaise = 25000L))
        val result = RecentCardsBuilder.buildRecentCards(
            transactions = input,
            nameResolver = { "Payee" }
        )
        assertEquals("₹250", result[0].amountText)
        assertFalse(result[0].isAmountUnknown)
    }

    @Test
    fun everyTransactionStatus_mappedCorrectlyAndNeverFailed() {
        val statuses = listOf(
            TransactionStatus.SUCCESS,
            TransactionStatus.PENDING,
            TransactionStatus.UNKNOWN,
            TransactionStatus.CANCELLED
        )

        statuses.forEachIndexed { index, status ->
            val input = listOf(testTx(id = index.toLong(), timestamp = 1000L, status = status))
            val result = RecentCardsBuilder.buildRecentCards(
                transactions = input,
                nameResolver = { "Payee" }
            )
            val card = result[0]
            assertNotEquals("FAILED", card.statusLabel.word)
            when (status) {
                TransactionStatus.SUCCESS -> {
                    assertEquals("SENT", card.statusLabel.word)
                    assertEquals(NoirStatusSent, card.statusLabel.color)
                }
                TransactionStatus.PENDING -> {
                    assertEquals("PENDING", card.statusLabel.word)
                    assertEquals(NoirStatusPending, card.statusLabel.color)
                }
                TransactionStatus.UNKNOWN -> {
                    assertEquals("UNKNOWN", card.statusLabel.word)
                    assertEquals(NoirStatusPending, card.statusLabel.color)
                }
                TransactionStatus.CANCELLED -> {
                    assertEquals("CANCELLED", card.statusLabel.word)
                    assertEquals(NoirStatusCancelled, card.statusLabel.color)
                }
                TransactionStatus.FAILED -> {
                    assertEquals("Failed", card.statusLabel.word)
                    assertEquals(NoirStatusCancelled, card.statusLabel.color)
                }
            }
        }
    }

    @Test
    fun usesNameResolverAndCustomDateFormatter() {
        val input = listOf(testTx(id = 99, timestamp = 1700000000000L))
        val result = RecentCardsBuilder.buildRecentCards(
            transactions = input,
            nameResolver = { "Dr. Ramesh" },
            relativeDateTimeFormatter = { "TODAY, 4:20 PM" }
        )
        assertEquals("Dr. Ramesh", result[0].displayName)
        assertEquals("TODAY, 4:20 PM", result[0].dateTimeLabel)
    }
}
