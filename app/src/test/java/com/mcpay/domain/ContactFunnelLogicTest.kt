package com.mcpay.domain

import com.mcpay.data.db.Favourite
import com.mcpay.data.db.Transaction
import com.mcpay.data.db.TransactionDirection
import com.mcpay.data.db.TransactionRail
import com.mcpay.data.db.TransactionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactFunnelLogicTest {

    // ── Normalization Tests ──────────────────────────────────────────

    @Test
    fun normalizeIndianMobile_variousValidFormats() {
        assertEquals("9876543210", ContactFunnelLogic.normalizeIndianMobile("+91 98765 43210"))
        assertEquals("9876543210", ContactFunnelLogic.normalizeIndianMobile("098765 43210"))
        assertEquals("9876543210", ContactFunnelLogic.normalizeIndianMobile("919876543210"))
        assertEquals("9876543210", ContactFunnelLogic.normalizeIndianMobile("98765-43210"))
        assertEquals("9876543210", ContactFunnelLogic.normalizeIndianMobile("(98765) 43210"))
        assertEquals("6123456789", ContactFunnelLogic.normalizeIndianMobile("6123456789"))
        assertEquals("7123456789", ContactFunnelLogic.normalizeIndianMobile("+917123456789"))
        assertEquals("8123456789", ContactFunnelLogic.normalizeIndianMobile("08123456789"))
    }

    @Test
    fun normalizeIndianMobile_invalidFormats_returnsNull() {
        assertNull(ContactFunnelLogic.normalizeIndianMobile("5123456789")) // Starts with 5
        assertNull(ContactFunnelLogic.normalizeIndianMobile("98765"))      // Too short
        assertNull(ContactFunnelLogic.normalizeIndianMobile("9876543210123")) // Too long
        assertNull(ContactFunnelLogic.normalizeIndianMobile(""))          // Empty
        assertNull(ContactFunnelLogic.normalizeIndianMobile(null))        // Null
        assertNull(ContactFunnelLogic.normalizeIndianMobile("user@upi"))  // UPI ID
    }

    // ── buildContactRows Tests ───────────────────────────────────────

    @Test
    fun buildContactRows_normalizesDeduplicatesAndSorts() {
        val raw = listOf(
            RawContactItem("Ramesh", "+91 98765 43210"),
            RawContactItem("ramesh", "098765 43210"), // duplicate of Ramesh with same clean phone
            RawContactItem("Aarav", "919876543211"),
            RawContactItem("Aarav", "919876543212"), // multiple numbers for Aarav
            RawContactItem("Invalid Contact", "5123456789"), // invalid phone, dropped
            RawContactItem("Bob", "+91 90000 00007")
        )

        val rows = ContactFunnelLogic.buildContactRows(raw)

        assertEquals(4, rows.size)
        // Alphabetical sort: Aarav (two numbers), Bob, Ramesh
        assertEquals("Aarav", rows[0].name)
        assertEquals("9876543211", rows[0].cleanPhone)
        assertEquals("+91 98765 43211", rows[0].displayPhone)

        assertEquals("Aarav", rows[1].name)
        assertEquals("9876543212", rows[1].cleanPhone)

        assertEquals("Bob", rows[2].name)
        assertEquals("9000000007", rows[2].cleanPhone)

        assertEquals("Ramesh", rows[3].name)
        assertEquals("9876543210", rows[3].cleanPhone)
    }

    // ── Search & matchesContact Tests ────────────────────────────────

    @Test
    fun matchesContact_emptyQuery_matchesAll() {
        assertTrue(ContactFunnelLogic.matchesContact("", "Aarav", "9876543210"))
        assertTrue(ContactFunnelLogic.matchesContact("   ", "Aarav", "9876543210"))
    }

    @Test
    fun matchesContact_nameMatching_caseInsensitive() {
        assertTrue(ContactFunnelLogic.matchesContact("aarav", "Aarav Mehta", "9876543210"))
        assertTrue(ContactFunnelLogic.matchesContact("MEHTA", "Aarav Mehta", "9876543210"))
        assertTrue(ContactFunnelLogic.matchesContact("rav", "Aarav Mehta", "9876543210"))
        assertFalse(ContactFunnelLogic.matchesContact("Pooja", "Aarav Mehta", "9876543210"))
    }

    @Test
    fun matchesContact_phoneMatching_threeOrMoreDigits() {
        // Query has 3+ digits matching substring in number
        assertTrue(ContactFunnelLogic.matchesContact("432", "Aarav", "9876543210"))
        assertTrue(ContactFunnelLogic.matchesContact("+91 987", "Aarav", "9876543210"))
        assertTrue(ContactFunnelLogic.matchesContact("0987", "Aarav", "9876543210"))
        assertTrue(ContactFunnelLogic.matchesContact("98-765", "Aarav", "9876543210"))

        // Fewer than 3 digits in query: must NOT match by phone number
        assertFalse(ContactFunnelLogic.matchesContact("98", "Aarav", "9876543210"))
        assertFalse(ContactFunnelLogic.matchesContact("+91 9", "Aarav", "9876543210"))
    }

    // ── buildRecentPeople Tests ──────────────────────────────────────

    private fun sampleTx(
        id: Long,
        timestamp: Long,
        payeeKey: String,
        payeeName: String? = null
    ): Transaction {
        return Transaction(
            id = id,
            direction = TransactionDirection.SENT,
            rail = TransactionRail.IVR,
            carrier = "Airtel",
            payeeKey = payeeKey,
            payeePhone = payeeKey,
            payeeName = payeeName,
            amountPaise = 10000L,
            status = TransactionStatus.SUCCESS,
            timestamp = timestamp
        )
    }

    @Test
    fun buildRecentPeople_distinctNewestFirstMaxThreeSkipsUpi() {
        val txs = listOf(
            sampleTx(1, 1000L, "9876543210", "Old Ramesh"),
            sampleTx(2, 5000L, "9876543210", "Ramesh"), // Most recent for 9876543210
            sampleTx(3, 4000L, "merchant@okaxis", "UPI Merchant"), // UPI ID, skipped!
            sampleTx(4, 3000L, "9000000006", "Pooja"),
            sampleTx(5, 2000L, "9000000004", null),
            sampleTx(6, 1500L, "9000000005", "Kiran") // Exceeds max 3
        )

        val recent = ContactFunnelLogic.buildRecentPeople(txs, max = 3)

        assertEquals(3, recent.size)
        // 1. Most recent: Ramesh at 5000L
        assertEquals("Ramesh", recent[0].name)
        assertEquals("9876543210", recent[0].cleanPhone)

        // 2. Pooja at 3000L (merchant@okaxis skipped)
        assertEquals("Pooja", recent[1].name)
        assertEquals("9000000006", recent[1].cleanPhone)

        // 3. 9000000004 at 2000L (payeeName was null, fallback to formatted display phone)
        assertEquals("+91 90000 00004", recent[2].name)
        assertEquals("9000000004", recent[2].cleanPhone)
    }

    @Test
    fun buildRecentPeople_withContactNameLookup_usesLookedUpName() {
        val txs = listOf(
            sampleTx(1, 2000L, "9000000004", null)
        )
        val lookup = { phone: String -> if (phone == "9000000004") "Looked Up Name" else null }
        val recent = ContactFunnelLogic.buildRecentPeople(txs, max = 3, contactNameLookup = lookup)

        assertEquals(1, recent.size)
        assertEquals("Looked Up Name", recent[0].name)
    }

    // ── filterFavouritesForContactScreen Tests ───────────────────────

    @Test
    fun filterFavouritesForContactScreen_retainsPhoneFavouritesOnly() {
        val favs = listOf(
            Favourite("9876543210"),
            Favourite("+91 90000 00006"),
            Favourite("friend@okhdfcbank"), // UPI ID
            Favourite("08123456789"),
            Favourite("invalid512345")
        )

        val filtered = ContactFunnelLogic.filterFavouritesForContactScreen(favs)

        assertEquals(3, filtered.size)
        assertEquals("9876543210", filtered[0].payeeKey)
        assertEquals("+91 90000 00006", filtered[1].payeeKey)
        assertEquals("08123456789", filtered[2].payeeKey)
    }
}
