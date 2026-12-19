package com.mcpay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfirmSheetStateBuilderTest {

    @Test
    fun airtel_bothMethodsEnabled() {
        val state = ConfirmSheetStateBuilder.buildConfirmSheetState(
            carrier = "Airtel",
            bankName = "State Bank of India",
            payeeName = "Ramesh Kumar",
            payeePhone = "9876543210",
            amountRupees = 250L
        )

        assertTrue(state.ussdOption.enabled)
        assertNull(state.ussdOption.reason)
        assertNull(state.ussdOption.warning)
        assertTrue(state.ivrOption.enabled)
        assertEquals("State Bank of India", state.bankDisplayName)
        assertEquals("Ramesh Kumar", state.payeeDisplayName)
        assertEquals(250L, state.amountRupees)
    }

    @Test
    fun jio_ussdDisabledWithReason_ivrEnabled() {
        val state = ConfirmSheetStateBuilder.buildConfirmSheetState(
            carrier = "Jio",
            bankName = "HDFC Bank",
            payeeName = null,
            payeePhone = "9876543210",
            amountRupees = 100L
        )

        assertFalse(state.ussdOption.enabled)
        assertNotNull(state.ussdOption.reason)
        assertTrue(state.ussdOption.reason!!.contains("Jio"))
        assertTrue(state.ivrOption.enabled)
        assertEquals("9876543210", state.payeeDisplayName)
    }

    @Test
    fun otherCarrier_bothMethodsEnabled_ussdHasWarning() {
        val state = ConfirmSheetStateBuilder.buildConfirmSheetState(
            carrier = "MTNL",
            bankName = null,
            payeeName = "",
            payeePhone = "9876543210",
            amountRupees = 50L
        )

        assertTrue(state.ussdOption.enabled)
        assertNotNull(state.ussdOption.warning)
        assertTrue(state.ivrOption.enabled)
        assertEquals("NO BANK LINKED", state.bankDisplayName)
        assertEquals("9876543210", state.payeeDisplayName)
    }
}
