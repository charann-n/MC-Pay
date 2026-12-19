package com.mcpay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarrierWarningTest {

    @Test
    fun carrierWarning_airtel_returnsNull() {
        assertNull(carrierWarning("Airtel"))
        assertNull(carrierWarning("airtel"))
        assertNull(carrierWarning(" Airtel "))
    }

    @Test
    fun carrierWarning_jio_mentionsCarrierAndCallMethod() {
        val warning = carrierWarning("Jio")
        assertNotNull(warning)
        assertTrue(warning!!.contains("Jio reportedly doesn't support USSD"))
        assertTrue(warning.contains("call method"))
        assertTrue(warning.contains("Pay contact"))
    }

    @Test
    fun carrierWarning_vi_mentionsUntested() {
        val warning = carrierWarning("Vi")
        assertNotNull(warning)
        assertEquals(
            "MC'pay's USSD hasn't been tested on your carrier. Scan QR may not work. Pay contact works normally.",
            warning
        )
    }

    @Test
    fun carrierWarning_bsnl_mentionsUntested() {
        val warning = carrierWarning("BSNL")
        assertNotNull(warning)
        assertEquals(
            "MC'pay's USSD hasn't been tested on your carrier. Scan QR may not work. Pay contact works normally.",
            warning
        )
    }

    @Test
    fun carrierWarning_other_mentionsUntested() {
        val warning = carrierWarning("Other")
        assertNotNull(warning)
        assertEquals(
            "MC'pay's USSD hasn't been tested on your carrier. Scan QR may not work. Pay contact works normally.",
            warning
        )
    }

    @Test
    fun carrierWarning_unknownCarrier_fallsBackToOther() {
        val warning = carrierWarning("Vodafone Idea")
        assertNotNull(warning)
        assertEquals(
            "MC'pay's USSD hasn't been tested on your carrier. Scan QR may not work. Pay contact works normally.",
            warning
        )
    }
}
