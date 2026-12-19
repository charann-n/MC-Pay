package com.mcpay.domain

import com.mcpay.data.db.Transaction
import com.mcpay.data.db.TransactionDirection
import com.mcpay.data.db.TransactionRail
import com.mcpay.data.db.TransactionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class HistoryLogicTest {

    private fun tx(
        id: Long,
        key: String = "9876543210",
        status: TransactionStatus = TransactionStatus.SUCCESS,
        amountPaise: Long? = 10000L,
        timestamp: Long,
        name: String? = "Riya Sharma",
    ): Transaction {
        return Transaction(
            id = id,
            direction = TransactionDirection.SENT,
            rail = TransactionRail.IVR,
            carrier = "Airtel",
            payeeKey = key,
            payeePhone = if (key.contains('@')) null else key,
            payeeUpiId = if (key.contains('@')) key else null,
            payeeName = name,
            amountPaise = amountPaise,
            status = status,
            timestamp = timestamp,
        )
    }

    @Test
    fun groupPaymentsByDate_labelsTodayYesterdayOlderAndPreviousYear() {
        val zone = ZoneId.of("Asia/Kolkata")
        val nowZdt = ZonedDateTime.of(2026, 11, 11, 14, 10, 0, 0, zone)
        val nowMs = nowZdt.toInstant().toEpochMilli()

        val todayMorning = ZonedDateTime.of(2026, 11, 11, 9, 0, 0, 0, zone).toInstant().toEpochMilli()
        val todayNoon = ZonedDateTime.of(2026, 11, 11, 12, 30, 0, 0, zone).toInstant().toEpochMilli()
        val yesterdayEve = ZonedDateTime.of(2026, 11, 10, 20, 15, 0, 0, zone).toInstant().toEpochMilli()
        val nov3SameYear = ZonedDateTime.of(2026, 11, 3, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val dec28PrevYear = ZonedDateTime.of(2025, 12, 28, 18, 45, 0, 0, zone).toInstant().toEpochMilli()

        val txs = listOf(
            tx(1, timestamp = dec28PrevYear),
            tx(2, timestamp = todayMorning),
            tx(3, timestamp = nov3SameYear),
            tx(4, timestamp = yesterdayEve),
            tx(5, timestamp = todayNoon),
        )

        val sections = groupPaymentsByDate(txs, nowMs = nowMs, zone = zone)
        assertEquals(listOf("TODAY", "YESTERDAY", "3 NOV", "28 DEC 2025"), sections.map { it.label })

        // Newest first inside TODAY
        assertEquals(listOf(5L, 2L), sections[0].items.map { it.id })
    }

    @Test
    fun groupPaymentsByDate_respectsMidnightBoundaryAcrossTimeZones() {
        val istZone = ZoneId.of("Asia/Kolkata")
        // 2026-11-11 00:05 IST (= 2026-11-10 18:35 UTC)
        val justAfterMidnightIst = ZonedDateTime.of(2026, 11, 11, 0, 5, 0, 0, istZone).toInstant().toEpochMilli()
        // 2026-11-10 23:55 IST (= 2026-11-10 18:25 UTC) -> same UTC date, different IST day!
        val justBeforeMidnightIst = ZonedDateTime.of(2026, 11, 10, 23, 55, 0, 0, istZone).toInstant().toEpochMilli()

        val nowIst = ZonedDateTime.of(2026, 11, 11, 10, 0, 0, 0, istZone).toInstant().toEpochMilli()
        val istSections = groupPaymentsByDate(
            listOf(tx(1, timestamp = justBeforeMidnightIst), tx(2, timestamp = justAfterMidnightIst)),
            nowMs = nowIst,
            zone = istZone,
        )
        assertEquals(listOf("TODAY", "YESTERDAY"), istSections.map { it.label })

        // In UTC at 2026-11-11 02:00 UTC, both IST timestamps above occurred on 2026-11-10 UTC -> YESTERDAY!
        val utcZone = ZoneId.of("UTC")
        val nowUtc = ZonedDateTime.of(2026, 11, 11, 2, 0, 0, 0, utcZone).toInstant().toEpochMilli()
        val utcSections = groupPaymentsByDate(
            listOf(tx(1, timestamp = justBeforeMidnightIst), tx(2, timestamp = justAfterMidnightIst)),
            nowMs = nowUtc,
            zone = utcZone,
        )
        assertEquals(listOf("YESTERDAY"), utcSections.map { it.label })
        assertEquals(listOf(2L, 1L), utcSections[0].items.map { it.id })
    }

    @Test
    fun groupPaymentsByDate_emptyReturnsEmpty() {
        assertTrue(groupPaymentsByDate(emptyList()).isEmpty())
    }

    @Test
    fun buildPeopleRows_computesCountTotalSuccessSkippingNullsAndOrdersNewestFirst() {
        val aliceTxs = listOf(
            tx(1, key = "9000000001", name = "Riya", status = TransactionStatus.SUCCESS, amountPaise = 45000L, timestamp = 1000L),
            tx(2, key = "9000000001", name = "Riya", status = TransactionStatus.SUCCESS, amountPaise = null, timestamp = 2000L),
            tx(3, key = "9000000001", name = "Riya", status = TransactionStatus.CANCELLED, amountPaise = 99900L, timestamp = 3000L),
            tx(4, key = "9000000001", name = "Riya", status = TransactionStatus.UNKNOWN, amountPaise = 5000L, timestamp = 5000L),
        )
        val bobTxs = listOf(
            tx(5, key = "meera@okaxis", name = "Meera", status = TransactionStatus.SUCCESS, amountPaise = 120000L, timestamp = 4000L),
        )
        val charlieTxs = listOf(
            tx(6, key = "9000000002", name = "Dev", status = TransactionStatus.SUCCESS, amountPaise = null, timestamp = 6000L),
        )

        val rows = buildPeopleRows(aliceTxs + bobTxs + charlieTxs) { it.payeeName ?: it.payeeKey }

        // Sorted by latestTimestamp desc: Dev (6000), Riya (5000), Meera (4000)
        assertEquals(listOf("9000000002", "9000000001", "meera@okaxis"), rows.map { it.payeeKey })

        val dev = rows[0]
        assertEquals(1, dev.paymentCount)
        assertEquals(0L, dev.totalSentPaise)
        assertTrue(dev.hasUnknownAmountsOnly)

        val riya = rows[1]
        assertEquals(4, riya.paymentCount)
        assertEquals(45000L, riya.totalSentPaise) // Skips null & non-SUCCESS!
        assertFalse(riya.hasUnknownAmountsOnly)

        val meera = rows[2]
        assertEquals(1, meera.paymentCount)
        assertEquals(120000L, meera.totalSentPaise)
        assertEquals("meera@okaxis", meera.subtitle)
    }

    @Test
    fun formatHistoryAmount_usesIndianGroupingAndHandlesUnknown() {
        assertEquals("₹450", HistoryLogic.formatHistoryAmount(45000L))
        assertEquals("₹1,200", HistoryLogic.formatHistoryAmount(120000L))
        assertEquals("₹250.50", HistoryLogic.formatHistoryAmount(25050L))
        assertEquals("Amount unknown", HistoryLogic.formatHistoryAmount(null))
        assertEquals("Amount unknown", HistoryLogic.formatHistoryAmount(0L))
    }
}
