package com.mcpay.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpiClipboardPolicyTest {

    @Test
    fun shouldClearUpiClipboard_returnsTrueOnlyForExactMcpayUpiLabel() {
        assertTrue(UpiClipboardPolicy.shouldClearUpiClipboard("mcpay_upi"))
        assertFalse(UpiClipboardPolicy.shouldClearUpiClipboard(null))
        assertFalse(UpiClipboardPolicy.shouldClearUpiClipboard(""))
        assertFalse(UpiClipboardPolicy.shouldClearUpiClipboard("UPI ID"))
        assertFalse(UpiClipboardPolicy.shouldClearUpiClipboard("MCPAY_UPI"))
        assertFalse(UpiClipboardPolicy.shouldClearUpiClipboard("other_app_label"))
    }
}
