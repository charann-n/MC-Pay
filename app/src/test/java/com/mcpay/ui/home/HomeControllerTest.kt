package com.mcpay.ui.home

import com.mcpay.data.db.TransactionRail
import com.mcpay.domain.CheckBalanceStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeControllerTest {

    @Test
    fun formatBankDisplayName_nullOrEmpty_returnsNoBankLinked() {
        assertEquals("NO BANK LINKED", HomeController.formatBankDisplayName(null))
        assertEquals("NO BANK LINKED", HomeController.formatBankDisplayName(""))
        assertEquals("NO BANK LINKED", HomeController.formatBankDisplayName("   "))
    }

    @Test
    fun formatBankDisplayName_validBank_returnsUppercase() {
        assertEquals("STATE BANK OF INDIA", HomeController.formatBankDisplayName("State Bank of India"))
        assertEquals("HDFC BANK", HomeController.formatBankDisplayName("  HDFC Bank  "))
    }

    @Test
    fun determineCheckBalanceAction_disabled_showsDisabledDialog() {
        val status = CheckBalanceStatus(enabled = false, reason = "Jio not supported")
        assertEquals(CheckBalanceAction.SHOW_DISABLED_DIALOG, HomeController.determineCheckBalanceAction(status))
    }

    @Test
    fun determineCheckBalanceAction_warning_showsWarningDialog() {
        val status = CheckBalanceStatus(enabled = true, warning = "Untested carrier")
        assertEquals(CheckBalanceAction.SHOW_WARNING_DIALOG, HomeController.determineCheckBalanceAction(status))
    }

    @Test
    fun determineCheckBalanceAction_enabledNoWarning_proceedsToCall() {
        val status = CheckBalanceStatus(enabled = true, reason = null, warning = null)
        assertEquals(CheckBalanceAction.PROCEED_TO_CALL, HomeController.determineCheckBalanceAction(status))
    }

    @Test
    fun formatUssdPrompt_withAmount_includesFormattedAmount() {
        val prompt = HomeController.formatUssdPrompt(
            amountPaise = 25000L,
            expectedAmountPaise = null,
            payeeDisplay = "Ramesh"
        )
        assertEquals("Did your payment of ₹250 to Ramesh succeed in the USSD dialer?", prompt)
    }

    @Test
    fun formatUssdPrompt_withExpectedAmountFallback_includesFormattedAmount() {
        val prompt = HomeController.formatUssdPrompt(
            amountPaise = null,
            expectedAmountPaise = 10000L,
            payeeDisplay = "Pooja"
        )
        assertEquals("Did your payment of ₹100 to Pooja succeed in the USSD dialer?", prompt)
    }

    @Test
    fun formatUssdPrompt_withoutAmount_excludesAmount() {
        val prompt = HomeController.formatUssdPrompt(
            amountPaise = null,
            expectedAmountPaise = null,
            payeeDisplay = "Ramesh"
        )
        assertEquals("Did your payment to Ramesh succeed in the USSD dialer?", prompt)
    }

    @Test
    fun buildUssdOutcomeSheetState_forIvr_returnsIvrSheetWithNotYet() {
        val state = HomeController.buildUssdOutcomeSheetState(
            rail = TransactionRail.IVR,
            amountPaise = 25000L,
            expectedAmountPaise = null,
            payeeDisplay = "Ramesh"
        )
        assertEquals("PAYMENT RESULT", state.title)
        assertEquals("Ramesh", state.payeeDisplay)
        assertEquals("₹250", state.formattedAmount)
        assertEquals("Did your payment of ₹250 to Ramesh succeed?", state.promptText)
        assertEquals("The bank calls you back after the first call. Answer after the second call.", state.subtitleText)
        assertEquals("NOT YET", state.notSureButtonText)
        assertTrue(state.isIvr)
        assertFalse(state.requiresAmountFollowUp)
    }

    @Test
    fun buildUssdOutcomeSheetState_withKnownAmount_populatesStateWithoutFollowUp() {
        val state = HomeController.buildUssdOutcomeSheetState(
            rail = TransactionRail.USSD,
            amountPaise = 25000L,
            expectedAmountPaise = null,
            payeeDisplay = "Ramesh"
        )!!
        assertEquals("PAYMENT RESULT", state.title)
        assertEquals("Ramesh", state.payeeDisplay)
        assertEquals("₹250", state.formattedAmount)
        assertEquals("Did your payment of ₹250 to Ramesh succeed in the USSD dialer?", state.promptText)
        assertEquals("USSD payments have no bank SMS. Your answer confirms this payment.", state.subtitleText)
        assertEquals("YES, PAID", state.yesButtonText)
        assertEquals("NO, IT FAILED OR I CANCELLED", state.noButtonText)
        assertEquals("NOT SURE", state.notSureButtonText)
        assertFalse(state.requiresAmountFollowUp)
    }

    @Test
    fun buildUssdOutcomeSheetState_withExpectedAmountFallback_populatesStateWithoutFollowUp() {
        val state = HomeController.buildUssdOutcomeSheetState(
            rail = TransactionRail.USSD,
            amountPaise = null,
            expectedAmountPaise = 10000L,
            payeeDisplay = "Pooja"
        )!!
        assertEquals("₹100", state.formattedAmount)
        assertEquals("Did your payment of ₹100 to Pooja succeed in the USSD dialer?", state.promptText)
        assertFalse(state.requiresAmountFollowUp)
    }

    @Test
    fun buildUssdOutcomeSheetState_withoutAmount_requiresAmountFollowUp() {
        val state = HomeController.buildUssdOutcomeSheetState(
            rail = TransactionRail.USSD,
            amountPaise = null,
            expectedAmountPaise = null,
            payeeDisplay = "Ramesh"
        )!!
        assertNull(state.formattedAmount)
        assertEquals("Did your payment to Ramesh succeed in the USSD dialer?", state.promptText)
        assertTrue(state.requiresAmountFollowUp)
    }
}
