package com.mcpay.domain

import com.mcpay.data.db.TransactionRail
import com.mcpay.data.db.TransactionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UssdOutcomeResolverTest {

    @Test
    fun yes_withAmount_setsSuccessAndPaise() {
        val input = UssdOutcomeInput(
            rail = TransactionRail.USSD,
            currentStatus = TransactionStatus.PENDING,
            elapsedSinceDialMs = 5_000L,
            alreadyPrompted = false,
            existingAmountPaise = null
        )
        val result = resolveUssdOutcome(input, UssdUserAction.YesPaid(amountRupees = 250L))

        assertEquals(TransactionStatus.SUCCESS, result.newStatus)
        assertEquals(25000L, result.newAmountPaise)
        assertTrue(result.markPrompted)
    }

    @Test
    fun yes_withSkippedAmount_preservesExistingAmount() {
        // Direct mobile flow where existing amount was 10000L (₹100)
        val input = UssdOutcomeInput(
            rail = TransactionRail.USSD,
            currentStatus = TransactionStatus.PENDING,
            elapsedSinceDialMs = 5_000L,
            alreadyPrompted = false,
            existingAmountPaise = 10000L
        )
        val result = resolveUssdOutcome(input, UssdUserAction.YesPaid(amountRupees = null))

        assertEquals(TransactionStatus.SUCCESS, result.newStatus)
        assertEquals(10000L, result.newAmountPaise)
        assertTrue(result.markPrompted)
    }

    @Test
    fun yes_withSkippedAmount_andNullExistingAmount_staysNull() {
        val input = UssdOutcomeInput(
            rail = TransactionRail.USSD,
            currentStatus = TransactionStatus.PENDING,
            elapsedSinceDialMs = 5_000L,
            alreadyPrompted = false,
            existingAmountPaise = null
        )
        val result = resolveUssdOutcome(input, UssdUserAction.YesPaid(amountRupees = null))

        assertEquals(TransactionStatus.SUCCESS, result.newStatus)
        assertNull(result.newAmountPaise)
        assertTrue(result.markPrompted)
    }

    @Test
    fun no_failedOrCancelled_setsCancelled() {
        val input = UssdOutcomeInput(
            rail = TransactionRail.USSD,
            currentStatus = TransactionStatus.PENDING,
            elapsedSinceDialMs = 4_000L,
            alreadyPrompted = false,
            existingAmountPaise = 5000L
        )
        val result = resolveUssdOutcome(input, UssdUserAction.NoFailedOrCancelled)

        assertEquals(TransactionStatus.CANCELLED, result.newStatus)
        assertEquals(5000L, result.newAmountPaise)
        assertTrue(result.markPrompted)
    }

    @Test
    fun notSure_setsUnknown() {
        val input = UssdOutcomeInput(
            rail = TransactionRail.USSD,
            currentStatus = TransactionStatus.PENDING,
            elapsedSinceDialMs = 4_000L,
            alreadyPrompted = false
        )
        val result = resolveUssdOutcome(input, UssdUserAction.NotSure)

        assertEquals(TransactionStatus.UNKNOWN, result.newStatus)
        assertTrue(result.markPrompted)
    }

    @Test
    fun dismissal_setsUnknown() {
        val input = UssdOutcomeInput(
            rail = TransactionRail.USSD,
            currentStatus = TransactionStatus.PENDING,
            elapsedSinceDialMs = 4_000L,
            alreadyPrompted = false
        )
        val result = resolveUssdOutcome(input, UssdUserAction.Dismissed)

        assertEquals(TransactionStatus.UNKNOWN, result.newStatus)
        assertTrue(result.markPrompted)
    }

    @Test
    fun timeout_whenPendingOlderThan30Minutes_becomesUnknown() {
        val input = UssdOutcomeInput(
            rail = TransactionRail.USSD,
            currentStatus = TransactionStatus.PENDING,
            elapsedSinceDialMs = USSD_ANSWER_TIMEOUT_MS + 1000L,
            alreadyPrompted = false
        )
        val result = resolveUssdOutcome(input, UssdUserAction.CheckTimeout)

        assertEquals(TransactionStatus.UNKNOWN, result.newStatus)
        assertTrue(result.markPrompted)
    }

    @Test
    fun timeout_whenPendingYoungerThan30Minutes_staysPending() {
        val input = UssdOutcomeInput(
            rail = TransactionRail.USSD,
            currentStatus = TransactionStatus.PENDING,
            elapsedSinceDialMs = USSD_ANSWER_TIMEOUT_MS - 1000L,
            alreadyPrompted = false
        )
        val result = resolveUssdOutcome(input, UssdUserAction.CheckTimeout)

        assertEquals(TransactionStatus.PENDING, result.newStatus)
        assertFalse(result.markPrompted)
    }

    @Test
    fun oneTimeRule_dialogNotAllowedIfAlreadyPrompted() {
        val canShow = UssdOutcomeResolver.canShowDialog(
            rail = TransactionRail.USSD,
            currentStatus = TransactionStatus.PENDING,
            elapsedSinceDialMs = 5_000L,
            alreadyPrompted = true
        )
        assertFalse(canShow)
    }

    @Test
    fun dialogNotAllowedIfElapsedLessThan3Seconds() {
        val canShow = UssdOutcomeResolver.canShowDialog(
            rail = TransactionRail.USSD,
            currentStatus = TransactionStatus.PENDING,
            elapsedSinceDialMs = 2_500L,
            alreadyPrompted = false
        )
        assertFalse(canShow)
    }

    @Test
    fun ivrRows_canShowDialogAndResolveOutcomeLikeUssd() {
        val canShow = UssdOutcomeResolver.canShowDialog(
            rail = TransactionRail.IVR,
            currentStatus = TransactionStatus.PENDING,
            elapsedSinceDialMs = 10_000L,
            alreadyPrompted = false
        )
        assertTrue(canShow)

        val input = UssdOutcomeInput(
            rail = TransactionRail.IVR,
            currentStatus = TransactionStatus.PENDING,
            elapsedSinceDialMs = 10_000L,
            existingAmountPaise = 5000L
        )

        // Yes -> SUCCESS, markPrompted = true (once-only)
        val yesResult = resolveUssdOutcome(input, UssdUserAction.YesPaid(amountRupees = 100L))
        assertEquals(TransactionStatus.SUCCESS, yesResult.newStatus)
        assertEquals(10_000L, yesResult.newAmountPaise)
        assertTrue(yesResult.markPrompted)

        // No -> CANCELLED, markPrompted = true (once-only)
        val noResult = resolveUssdOutcome(input, UssdUserAction.NoFailedOrCancelled)
        assertEquals(TransactionStatus.CANCELLED, noResult.newStatus)
        assertEquals(5000L, noResult.newAmountPaise)
        assertTrue(noResult.markPrompted)

        // Not yet -> stays PENDING, markPrompted = false (dialog shows again on next return)
        val notYetResult = resolveUssdOutcome(input, UssdUserAction.NotYet)
        assertEquals(TransactionStatus.PENDING, notYetResult.newStatus)
        assertEquals(5000L, notYetResult.newAmountPaise)
        assertFalse(notYetResult.markPrompted)
        assertTrue(
            UssdOutcomeResolver.canShowDialog(
                rail = TransactionRail.IVR,
                currentStatus = notYetResult.newStatus,
                elapsedSinceDialMs = 15_000L,
                alreadyPrompted = notYetResult.markPrompted
            )
        )

        // Once-only rule: after Yes/No marks prompted = true, dialog is not offered again
        assertFalse(
            UssdOutcomeResolver.canShowDialog(
                rail = TransactionRail.IVR,
                currentStatus = TransactionStatus.PENDING,
                elapsedSinceDialMs = 15_000L,
                alreadyPrompted = true
            )
        )

        // Restart safety: stale PENDING IVR row past 30m timeout becomes UNKNOWN
        val timeoutResult = resolveUssdOutcome(
            input.copy(elapsedSinceDialMs = USSD_ANSWER_TIMEOUT_MS + 1000L),
            UssdUserAction.CheckTimeout
        )
        assertEquals(TransactionStatus.UNKNOWN, timeoutResult.newStatus)
        assertTrue(timeoutResult.markPrompted)

        // Resolve later works for UNKNOWN IVR rows
        assertTrue(
            UssdOutcomeResolver.canShowResolveLater(
                rail = TransactionRail.IVR,
                currentStatus = TransactionStatus.UNKNOWN,
                elapsedSinceDialMs = 60_000L,
                alreadyResolvedLater = false
            )
        )
    }

    @Test
    fun resolveLater_allowedForUnknownAndPendingOlderThan3s() {
        // UNKNOWN USSD row: allowed
        assertTrue(
            UssdOutcomeResolver.canShowResolveLater(
                rail = TransactionRail.USSD,
                currentStatus = TransactionStatus.UNKNOWN,
                elapsedSinceDialMs = 60_000L,
                alreadyResolvedLater = false
            )
        )

        // PENDING USSD row older than 3s: allowed
        assertTrue(
            UssdOutcomeResolver.canShowResolveLater(
                rail = TransactionRail.USSD,
                currentStatus = TransactionStatus.PENDING,
                elapsedSinceDialMs = 4_000L,
                alreadyResolvedLater = false
            )
        )

        // PENDING USSD row younger than 3s: disallowed
        assertFalse(
            UssdOutcomeResolver.canShowResolveLater(
                rail = TransactionRail.USSD,
                currentStatus = TransactionStatus.PENDING,
                elapsedSinceDialMs = 2_000L,
                alreadyResolvedLater = false
            )
        )

        // SUCCESS or CANCELLED rows are final: disallowed
        assertFalse(
            UssdOutcomeResolver.canShowResolveLater(
                rail = TransactionRail.USSD,
                currentStatus = TransactionStatus.SUCCESS,
                elapsedSinceDialMs = 60_000L,
                alreadyResolvedLater = false
            )
        )
        assertFalse(
            UssdOutcomeResolver.canShowResolveLater(
                rail = TransactionRail.USSD,
                currentStatus = TransactionStatus.CANCELLED,
                elapsedSinceDialMs = 60_000L,
                alreadyResolvedLater = false
            )
        )

        // IVR rail: allowed (same rules as USSD)
        assertTrue(
            UssdOutcomeResolver.canShowResolveLater(
                rail = TransactionRail.IVR,
                currentStatus = TransactionStatus.UNKNOWN,
                elapsedSinceDialMs = 60_000L,
                alreadyResolvedLater = false
            )
        )
        assertFalse(
            UssdOutcomeResolver.canShowResolveLater(
                rail = TransactionRail.IVR,
                currentStatus = TransactionStatus.UNKNOWN,
                elapsedSinceDialMs = 60_000L,
                alreadyResolvedLater = true
            )
        )

        // Already resolved later: disallowed (one-time rule)
        assertFalse(
            UssdOutcomeResolver.canShowResolveLater(
                rail = TransactionRail.USSD,
                currentStatus = TransactionStatus.UNKNOWN,
                elapsedSinceDialMs = 60_000L,
                alreadyResolvedLater = true
            )
        )
    }

    @Test
    fun resolveLater_yesAndNoActions() {
        val inputUnknown = UssdOutcomeInput(
            rail = TransactionRail.USSD,
            currentStatus = TransactionStatus.UNKNOWN,
            elapsedSinceDialMs = 60_000L,
            alreadyResolvedLater = false,
            existingAmountPaise = null
        )

        val yesResult = resolveUssdOutcome(inputUnknown, UssdUserAction.ResolveLaterYes(amountRupees = 500L))
        assertEquals(TransactionStatus.SUCCESS, yesResult.newStatus)
        assertEquals(50000L, yesResult.newAmountPaise)
        assertTrue(yesResult.markResolvedLater)

        val noResult = resolveUssdOutcome(inputUnknown, UssdUserAction.ResolveLaterNo)
        assertEquals(TransactionStatus.CANCELLED, noResult.newStatus)
        assertTrue(noResult.markResolvedLater)
    }
}
