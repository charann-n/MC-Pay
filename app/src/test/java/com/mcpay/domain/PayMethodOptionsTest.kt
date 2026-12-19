package com.mcpay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PayMethodOptionsTest {

    @Test
    fun airtel_bothMethodsEnabled_noWarningsOrReasons() {
        val options = payMethodOptions("Airtel")
        assertEquals(2, options.size)

        val ussd = options.first { it.method == PayContactMethod.USSD }
        assertTrue(ussd.enabled)
        assertNull(ussd.reason)
        assertNull(ussd.warning)

        val ivr = options.first { it.method == PayContactMethod.IVR }
        assertTrue(ivr.enabled)
        assertNull(ivr.reason)
        assertNull(ivr.warning)
    }

    @Test
    fun airtel_caseInsensitive_trimmed_bothMethodsEnabled() {
        val options = payMethodOptions("   airtel   ")
        val ussd = options.first { it.method == PayContactMethod.USSD }
        assertTrue(ussd.enabled)
        assertNull(ussd.reason)
        assertNull(ussd.warning)

        val ivr = options.first { it.method == PayContactMethod.IVR }
        assertTrue(ivr.enabled)
    }

    @Test
    fun jio_ussdDisabledWithReason_ivrEnabled() {
        val options = payMethodOptions("Jio")
        val ussd = options.first { it.method == PayContactMethod.USSD }
        assertFalse(ussd.enabled)
        assertEquals("Jio reportedly doesn't support USSD (*99#). Use the call method.", ussd.reason)
        assertNull(ussd.warning)

        val ivr = options.first { it.method == PayContactMethod.IVR }
        assertTrue(ivr.enabled)
        assertNull(ivr.reason)
        assertNull(ivr.warning)
    }

    @Test
    fun vi_bothMethodsEnabled_ussdShowsUntestedWarning() {
        val options = payMethodOptions("Vi")
        val ussd = options.first { it.method == PayContactMethod.USSD }
        assertTrue(ussd.enabled)
        assertNull(ussd.reason)
        assertEquals(
            "MC'pay's USSD hasn't been tested on your carrier. Scan QR may not work. Pay contact works normally.",
            ussd.warning
        )

        val ivr = options.first { it.method == PayContactMethod.IVR }
        assertTrue(ivr.enabled)
        assertNull(ivr.reason)
        assertNull(ivr.warning)
    }

    @Test
    fun bsnl_bothMethodsEnabled_ussdShowsUntestedWarning() {
        val options = payMethodOptions("BSNL")
        val ussd = options.first { it.method == PayContactMethod.USSD }
        assertTrue(ussd.enabled)
        assertNull(ussd.reason)
        assertEquals(
            "MC'pay's USSD hasn't been tested on your carrier. Scan QR may not work. Pay contact works normally.",
            ussd.warning
        )

        val ivr = options.first { it.method == PayContactMethod.IVR }
        assertTrue(ivr.enabled)
        assertNull(ivr.reason)
        assertNull(ivr.warning)
    }

    @Test
    fun otherCarrier_bothMethodsEnabled_ussdShowsWarning() {
        val options = payMethodOptions("Other")
        val ussd = options.first { it.method == PayContactMethod.USSD }
        assertTrue(ussd.enabled)
        assertNull(ussd.reason)
        assertEquals(
            "MC'pay's USSD hasn't been tested on your carrier. Scan QR may not work. Pay contact works normally.",
            ussd.warning
        )

        val ivr = options.first { it.method == PayContactMethod.IVR }
        assertTrue(ivr.enabled)
        assertNull(ivr.reason)
        assertNull(ivr.warning)
    }

    @Test
    fun unknownCustomCarrier_bothMethodsEnabled_ussdShowsWarning() {
        val options = payMethodOptions("MTNL")
        val ussd = options.first { it.method == PayContactMethod.USSD }
        assertTrue(ussd.enabled)
        assertNull(ussd.reason)
        assertEquals(
            "MC'pay's USSD hasn't been tested on your carrier. Scan QR may not work. Pay contact works normally.",
            ussd.warning
        )

        val ivr = options.first { it.method == PayContactMethod.IVR }
        assertTrue(ivr.enabled)
    }
}
