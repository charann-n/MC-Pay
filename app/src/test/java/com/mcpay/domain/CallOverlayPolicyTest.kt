package com.mcpay.domain

import com.mcpay.data.db.TransactionRail
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallOverlayPolicyTest {

    @Test
    fun `IVR rail allows call overlay, volume changes, and IN_CALL_1`() {
        assertTrue(allowsCallOverlayAndVolume(PaymentRailType.IVR))
        assertTrue(allowsCallOverlayAndVolume(PaymentPath.IVR))
        assertTrue(allowsCallOverlayAndVolume(TransactionRail.IVR))
        assertTrue(allowsCallOverlayAndVolume("IVR"))
        assertTrue(allowsCallOverlayAndVolume("ivr"))
        assertTrue(allowsCallOverlayAndVolume("  IVR  "))
    }

    @Test
    fun `USSD rail never allows call overlay, volume changes, or IN_CALL_1 for both UPI-ID and direct-mobile paths`() {
        // Rail enum
        assertFalse(allowsCallOverlayAndVolume(PaymentRailType.USSD))
        assertFalse(allowsCallOverlayAndVolume(TransactionRail.USSD))

        // Both USSD paths: UPI-ID path and direct-mobile path
        assertFalse(allowsCallOverlayAndVolume(PaymentPath.USSD_UPI_ID))
        assertFalse(allowsCallOverlayAndVolume(PaymentPath.USSD_DIRECT_MOBILE))

        // String forms
        assertFalse(allowsCallOverlayAndVolume("USSD"))
        assertFalse(allowsCallOverlayAndVolume("ussd"))
        assertFalse(allowsCallOverlayAndVolume("  USSD  "))
    }

    @Test
    fun `null or empty or unknown strings return false`() {
        assertFalse(allowsCallOverlayAndVolume(null as String?))
        assertFalse(allowsCallOverlayAndVolume(""))
        assertFalse(allowsCallOverlayAndVolume("   "))
        assertFalse(allowsCallOverlayAndVolume("UNKNOWN"))
        assertFalse(allowsCallOverlayAndVolume("OTHER"))
    }
}
