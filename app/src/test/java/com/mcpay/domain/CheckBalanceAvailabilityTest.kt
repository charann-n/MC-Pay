package com.mcpay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckBalanceAvailabilityTest {

    @Test
    fun `Airtel is fully enabled with no reason and no warning`() {
        val result = checkBalanceAvailability("Airtel")
        assertTrue(result.enabled)
        assertNull(result.reason)
        assertNull(result.warning)

        // Case and whitespace insensitivity
        val lower = checkBalanceAvailability("  airtel  ")
        assertTrue(lower.enabled)
        assertNull(lower.reason)
        assertNull(lower.warning)
    }

    @Test
    fun `Jio is disabled with specific reason`() {
        val result = checkBalanceAvailability("Jio")
        assertFalse(result.enabled)
        assertEquals("Jio reportedly doesn't support USSD (*99#).", result.reason)
        assertNull(result.warning)
    }

    @Test
    fun `Vi is enabled with untested warning`() {
        val result = checkBalanceAvailability("Vi")
        assertTrue(result.enabled)
        assertNull(result.reason)
        assertEquals("MC'pay's USSD hasn't been tested on your carrier. Scan QR may not work. Pay contact works normally.", result.warning)
    }

    @Test
    fun `BSNL is enabled with untested warning`() {
        val result = checkBalanceAvailability("BSNL")
        assertTrue(result.enabled)
        assertNull(result.reason)
        assertEquals("MC'pay's USSD hasn't been tested on your carrier. Scan QR may not work. Pay contact works normally.", result.warning)
    }

    @Test
    fun `Other carrier is enabled with tested warning`() {
        val result = checkBalanceAvailability("Other")
        assertTrue(result.enabled)
        assertNull(result.reason)
        assertEquals("MC'pay's USSD hasn't been tested on your carrier. Scan QR may not work. Pay contact works normally.", result.warning)

        val custom = checkBalanceAvailability("Vodafone UK")
        assertTrue(custom.enabled)
        assertNull(custom.reason)
        assertNotNull(custom.warning)
    }

    @Test
    fun `Check balance URI equals tel star 99 star 3 hash encoded and has no digits other than 99 and 3`() {
        val uri = DialerUriBuilder.buildUssdCheckBalanceUri()
        assertEquals("tel:*99*3%23", uri)

        // Verify dialed USSD code contains only digits 99 and 3 (no user data)
        val rawUssd = DialerUriBuilder.USSD_CHECK_BALANCE
        assertEquals("*99*3#", rawUssd)
        val digits = rawUssd.filter { it.isDigit() }
        assertEquals("993", digits)
        assertTrue(digits.all { it == '9' || it == '3' })
    }
}
