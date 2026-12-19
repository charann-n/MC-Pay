package com.mcpay.ui.noir

import com.mcpay.data.db.TransactionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class NoirStatusLabelTest {

    @Test
    fun success_mapsToSentAndSentGreen() {
        val result = statusLabelFor(TransactionStatus.SUCCESS)
        assertEquals("SENT", result.word)
        assertEquals(NoirStatusSent, result.color)
        assertNotEquals("FAILED", result.word)
    }

    @Test
    fun pending_mapsToPendingAndAmber() {
        val result = statusLabelFor(TransactionStatus.PENDING)
        assertEquals("PENDING", result.word)
        assertEquals(NoirStatusPending, result.color)
        assertNotEquals("FAILED", result.word)
    }

    @Test
    fun unknown_mapsToUnknownAndAmber() {
        val result = statusLabelFor(TransactionStatus.UNKNOWN)
        assertEquals("UNKNOWN", result.word)
        assertEquals(NoirStatusPending, result.color)
        assertNotEquals("FAILED", result.word)
    }

    @Test
    fun cancelled_mapsToCancelledAndGrey() {
        val result = statusLabelFor(TransactionStatus.CANCELLED)
        assertEquals("CANCELLED", result.word)
        assertEquals(NoirStatusCancelled, result.color)
        assertNotEquals("FAILED", result.word)
    }

    @Test
    fun nullStatus_defaultsToUnknownAndNeverFailed() {
        val result = statusLabelFor(null)
        assertEquals("UNKNOWN", result.word)
        assertEquals(NoirStatusPending, result.color)
        assertNotEquals("FAILED", result.word)
    }

    @Test
    fun allValuesTested_neverOutputsFailed() {
        TransactionStatus.values().forEach { status ->
            val result = statusLabelFor(status)
            assertNotEquals("FAILED", result.word)
        }
    }
}
