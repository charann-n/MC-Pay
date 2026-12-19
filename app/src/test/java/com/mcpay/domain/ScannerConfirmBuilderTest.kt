package com.mcpay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScannerConfirmBuilderTest {

    @Test
    fun buildConfirmState_ussdAllow_normalP2P() {
        val qr = UpiQr(
            upiId = "rahul@okaxis",
            name = "Rahul Sharma",
            expectedAmountPaise = null,
            looksLikeMerchant = false
        )
        val gate = GateResult.Allow(rail = GateRail.USSD, warning = null)

        val state = ScannerConfirmBuilder.buildConfirmState(qr, gate)

        assertEquals("rahul@okaxis", state.upiId)
        assertEquals("Rahul Sharma", state.payeeName)
        assertNull(state.amountHint)
        assertNull(state.merchantWarning)
        assertNull(state.gateWarning)
        assertEquals(ConfirmActionType.ALLOW_USSD, state.actionType)
        assertNull(state.explanationText)
        assertNull(state.ivrPhone)
    }

    @Test
    fun buildConfirmState_ussdAllow_withWarning() {
        val qr = UpiQr(
            upiId = "rahul@okaxis",
            name = "Rahul Sharma",
            expectedAmountPaise = null,
            looksLikeMerchant = false
        )
        val gate = GateResult.Allow(rail = GateRail.USSD, warning = "Not tested on your carrier")

        val state = ScannerConfirmBuilder.buildConfirmState(qr, gate)

        assertEquals(ConfirmActionType.ALLOW_USSD, state.actionType)
        assertEquals("Not tested on your carrier", state.gateWarning)
    }

    @Test
    fun buildConfirmState_ivrRoute_numberStyleIdOnJio() {
        val qr = UpiQr(
            upiId = "9876543210@ybl",
            name = "Priya",
            expectedAmountPaise = null,
            looksLikeMerchant = false
        )
        val gate = GateResult.Allow(rail = GateRail.IVR("9876543210"), warning = null)

        val state = ScannerConfirmBuilder.buildConfirmState(qr, gate)

        assertEquals("9876543210@ybl", state.upiId)
        assertEquals("Priya", state.payeeName)
        assertEquals(ConfirmActionType.ROUTE_IVR, state.actionType)
        assertEquals("9876543210", state.ivrPhone)
        assertEquals(
            "Your carrier doesn't support USSD. This ID has a mobile number, so MC'pay will pay it with the call method.",
            state.explanationText
        )
        assertNull(state.gateWarning)
    }

    @Test
    fun buildConfirmState_blocked_nonNumberIdOnJio() {
        val qr = UpiQr(
            upiId = "shop@okaxis",
            name = "General Store",
            expectedAmountPaise = null,
            looksLikeMerchant = false
        )
        val reason = "Jio does not support USSD (*99#). Payments to a non-mobile UPI ID cannot be completed without internet."
        val gate = GateResult.Block(reason = reason)

        val state = ScannerConfirmBuilder.buildConfirmState(qr, gate)

        assertEquals(ConfirmActionType.BLOCKED, state.actionType)
        assertEquals(reason, state.explanationText)
        assertNull(state.ivrPhone)
        assertNull(state.gateWarning)
    }

    @Test
    fun buildConfirmState_merchantWarning_showsWarning() {
        val qr = UpiQr(
            upiId = "merchant@paytm",
            name = "Chai Stall",
            expectedAmountPaise = null,
            looksLikeMerchant = true
        )
        val gate = GateResult.Allow(rail = GateRail.USSD)

        val state = ScannerConfirmBuilder.buildConfirmState(qr, gate)

        assertEquals(
            "This looks like a shop QR. USSD may not accept it. Continue anyway?",
            state.merchantWarning
        )
        assertEquals(ConfirmActionType.ALLOW_USSD, state.actionType)
    }

    @Test
    fun buildConfirmState_qrWithAmount_formatsHint() {
        val qr = UpiQr(
            upiId = "friend@upi",
            name = "Amit",
            expectedAmountPaise = 25000L, // ₹250
            looksLikeMerchant = false
        )
        val gate = GateResult.Allow(rail = GateRail.USSD)

        val state = ScannerConfirmBuilder.buildConfirmState(qr, gate)

        assertEquals("The QR asks for ₹250", state.amountHint)
        assertEquals(25000L, state.expectedAmountPaise)
    }

    @Test
    fun buildConfirmState_qrWithDecimalsAmount_formatsHint() {
        val qr = UpiQr(
            upiId = "friend@upi",
            name = "Amit",
            expectedAmountPaise = 25050L, // ₹250.50
            looksLikeMerchant = false
        )
        val gate = GateResult.Allow(rail = GateRail.USSD)

        val state = ScannerConfirmBuilder.buildConfirmState(qr, gate)

        assertEquals("The QR asks for ₹250.50", state.amountHint)
    }

    @Test
    fun buildConfirmState_qrWithoutName_payeeNameIsNull() {
        val qr = UpiQr(
            upiId = "anonymous@okhdfcbank",
            name = null,
            expectedAmountPaise = null,
            looksLikeMerchant = false
        )
        val gate = GateResult.Allow(rail = GateRail.USSD)

        val state = ScannerConfirmBuilder.buildConfirmState(qr, gate)

        assertNull(state.payeeName)
        assertEquals("anonymous@okhdfcbank", state.upiId)
    }

    @Test
    fun buildConfirmState_extractsPhonePartForMobileUpiId() {
        val qr = UpiQr(
            upiId = "9876543210@paytm",
            name = "Suresh",
            expectedAmountPaise = null,
            looksLikeMerchant = false
        )
        val gate = GateResult.Allow(rail = GateRail.USSD)

        val state = ScannerConfirmBuilder.buildConfirmState(qr, gate)

        assertEquals("9876543210", state.phonePart)
    }

    @Test
    fun buildConfirmState_phonePartIsNullForAlphanumericUpiId() {
        val qr = UpiQr(
            upiId = "alice@okaxis",
            name = "Alice",
            expectedAmountPaise = null,
            looksLikeMerchant = false
        )
        val gate = GateResult.Allow(rail = GateRail.USSD)

        val state = ScannerConfirmBuilder.buildConfirmState(qr, gate)

        assertNull(state.phonePart)
    }
}
