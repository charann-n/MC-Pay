package com.mcpay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanDestinationTest {

    private val nameStyleQr = UpiQr(
        upiId = "merchant@icici",
        name = "SuperMart",
        expectedAmountPaise = null,
        looksLikeMerchant = false
    )

    private val numberStyleQr = UpiQr(
        upiId = "9876543210@ybl",
        name = "Aarav Sharma",
        expectedAmountPaise = null,
        looksLikeMerchant = false
    )

    @Test
    fun airtel_withNameStyleQr_allowsUssdOnly() {
        val dest = ScanDestinationBuilder.buildScanDestination(nameStyleQr, "Airtel")
        assertTrue(dest is ScanDestination.GoToAmount)
        val goto = dest as ScanDestination.GoToAmount
        assertEquals("merchant@icici", goto.payee.upiId)
        assertNull(goto.payee.phone)
        assertEquals("SuperMart", goto.payee.displayName)
        assertEquals(1, goto.methods.size)
        assertEquals(PayContactMethod.USSD, goto.methods[0].method)
        assertTrue(goto.methods[0].enabled)
    }

    @Test
    fun airtel_withNumberStyleQr_allowsBothUssdAndCall() {
        val dest = ScanDestinationBuilder.buildScanDestination(numberStyleQr, "Airtel")
        assertTrue(dest is ScanDestination.GoToAmount)
        val goto = dest as ScanDestination.GoToAmount
        assertEquals("9876543210@ybl", goto.payee.upiId)
        assertEquals("9876543210", goto.payee.phone)
        assertEquals("Aarav Sharma", goto.payee.displayName)
        assertEquals(2, goto.methods.size)
        assertTrue(goto.methods.any { it.method == PayContactMethod.USSD && it.enabled })
        assertTrue(goto.methods.any { it.method == PayContactMethod.IVR && it.enabled })
    }

    @Test
    fun jio_withNameStyleQr_blocksWithReason() {
        val dest = ScanDestinationBuilder.buildScanDestination(nameStyleQr, "Jio")
        assertTrue(dest is ScanDestination.Blocked)
        val blocked = dest as ScanDestination.Blocked
        assertTrue(blocked.reason.contains("Jio does not support USSD"))
    }

    @Test
    fun jio_withNumberStyleQr_routesWithDisabledUssdAndEnabledCall() {
        val dest = ScanDestinationBuilder.buildScanDestination(numberStyleQr, "Jio")
        assertTrue(dest is ScanDestination.GoToAmount)
        val goto = dest as ScanDestination.GoToAmount
        assertEquals("9876543210", goto.payee.phone)
        val ussd = goto.methods.first { it.method == PayContactMethod.USSD }
        val ivr = goto.methods.first { it.method == PayContactMethod.IVR }
        assertFalse(ussd.enabled)
        assertTrue(ussd.reason?.contains("Jio reportedly doesn't support USSD") == true)
        assertTrue(ivr.enabled)
    }

    @Test
    fun vi_withNameStyleQr_allowsUssdWithWarning() {
        val dest = ScanDestinationBuilder.buildScanDestination(nameStyleQr, "Vi")
        assertTrue(dest is ScanDestination.GoToAmount)
        val goto = dest as ScanDestination.GoToAmount
        assertEquals(1, goto.methods.size)
        assertTrue(goto.methods[0].enabled)
        assertEquals("Not tested on your carrier", goto.methods[0].warning)
    }

    @Test
    fun vi_withNumberStyleQr_allowsBothUssdAndCallWithWarning() {
        val dest = ScanDestinationBuilder.buildScanDestination(numberStyleQr, "Vi")
        assertTrue(dest is ScanDestination.GoToAmount)
        val goto = dest as ScanDestination.GoToAmount
        assertEquals("9876543210", goto.payee.phone)
        val ussd = goto.methods.first { it.method == PayContactMethod.USSD }
        val ivr = goto.methods.first { it.method == PayContactMethod.IVR }
        assertTrue(ussd.enabled)
        assertNotNull(ussd.warning)
        assertTrue(ivr.enabled)
    }

    @Test
    fun bsnl_withNameStyleQr_allowsUssdWithWarning() {
        val dest = ScanDestinationBuilder.buildScanDestination(nameStyleQr, "BSNL")
        assertTrue(dest is ScanDestination.GoToAmount)
        val goto = dest as ScanDestination.GoToAmount
        assertEquals(1, goto.methods.size)
        assertTrue(goto.methods[0].enabled)
        assertEquals("Not tested on your carrier", goto.methods[0].warning)
    }

    @Test
    fun bsnl_withNumberStyleQr_allowsBothUssdAndCallWithWarning() {
        val dest = ScanDestinationBuilder.buildScanDestination(numberStyleQr, "BSNL")
        assertTrue(dest is ScanDestination.GoToAmount)
        val goto = dest as ScanDestination.GoToAmount
        assertEquals("9876543210", goto.payee.phone)
        val ussd = goto.methods.first { it.method == PayContactMethod.USSD }
        val ivr = goto.methods.first { it.method == PayContactMethod.IVR }
        assertTrue(ussd.enabled)
        assertNotNull(ussd.warning)
        assertTrue(ivr.enabled)
    }

    @Test
    fun other_withNameStyleQr_allowsUssdWithWarning() {
        val dest = ScanDestinationBuilder.buildScanDestination(nameStyleQr, "Other")
        assertTrue(dest is ScanDestination.GoToAmount)
        val goto = dest as ScanDestination.GoToAmount
        assertEquals(1, goto.methods.size)
        assertTrue(goto.methods[0].enabled)
        assertEquals("Not tested on your carrier", goto.methods[0].warning)
        assertTrue(goto.notes.contains("Not tested on your carrier"))
    }

    @Test
    fun other_withNumberStyleQr_allowsBothWithWarning() {
        val dest = ScanDestinationBuilder.buildScanDestination(numberStyleQr, "Other")
        assertTrue(dest is ScanDestination.GoToAmount)
        val goto = dest as ScanDestination.GoToAmount
        assertEquals("9876543210", goto.payee.phone)
        assertTrue(goto.notes.contains("Not tested on your carrier"))
    }

    @Test
    fun merchantQr_addsMerchantWarningNote() {
        val merchantQr = nameStyleQr.copy(looksLikeMerchant = true)
        val dest = ScanDestinationBuilder.buildScanDestination(merchantQr, "Airtel")
        assertTrue(dest is ScanDestination.GoToAmount)
        val goto = dest as ScanDestination.GoToAmount
        assertNotNull(goto.payee.merchantWarning)
        assertTrue(goto.notes.any { it.contains("This looks like a shop QR") })
    }

    @Test
    fun qrWithAmount_prefillsExpectedAmountInRupees() {
        val qrWithAmt = numberStyleQr.copy(expectedAmountPaise = 25000L) // ₹250
        val dest = ScanDestinationBuilder.buildScanDestination(qrWithAmt, "Airtel")
        assertTrue(dest is ScanDestination.GoToAmount)
        val goto = dest as ScanDestination.GoToAmount
        assertEquals(250L, goto.payee.prefilledRupees)
    }

    @Test
    fun qrWithoutName_defaultsDisplayNameToPhoneOrUpiId() {
        val qrNoName = numberStyleQr.copy(name = null)
        val dest = ScanDestinationBuilder.buildScanDestination(qrNoName, "Airtel")
        assertTrue(dest is ScanDestination.GoToAmount)
        val goto = dest as ScanDestination.GoToAmount
        assertNull(goto.payee.name)
        assertEquals("9876543210", goto.payee.displayName)
    }
}
