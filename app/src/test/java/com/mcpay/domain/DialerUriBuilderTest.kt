package com.mcpay.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DialerUriBuilderTest {

    @Test
    fun ussdCode_producesEncodedHashUri() {
        val uri = buildDialerUri("*99#")
        assertEquals("tel:*99%23", uri)
    }

    @Test
    fun ivrNumber_producesTelUri() {
        val uri = buildDialerUri("08045163666")
        assertEquals("tel:08045163666", uri)
    }

    @Test
    fun leadingAndTrailingWhitespace_isTrimmed() {
        assertEquals("tel:*99%23", buildDialerUri("   *99#   "))
        assertEquals("tel:08045163666", buildDialerUri("\t 08045163666 \n"))
    }

    @Test
    fun constants_and_helpers_produceExpectedUris() {
        assertEquals("tel:*99%23", DialerUriBuilder.buildUssdUri())
        assertEquals("tel:08045163666", DialerUriBuilder.buildIvrUri())
        assertEquals("tel:*99*1*3%23", DialerUriBuilder.buildUssdSendToUpiIdUri())
    }

    @Test
    fun ussdSendToUpiId_producesExactUriWithoutAtSymbol() {
        val uri = DialerUriBuilder.buildDialerUri(DialerUriBuilder.USSD_SEND_TO_UPI_ID)
        assertEquals("tel:*99*1*3%23", uri)
        org.junit.Assert.assertFalse(uri.contains("@"))
    }

    @Test
    fun ussdDirectMobileSendUri_producesExactUriWithMobileAndAmount() {
        val uri = DialerUriBuilder.buildUssdDirectMobileSendUri("9876543210", "250")
        assertEquals("tel:*99*1*1*9876543210*250*1%23", uri)
        org.junit.Assert.assertFalse(uri.contains("@"))
    }

    @Test
    fun checkBalanceUri_producesExactUriWithoutUserData() {
        val uri = DialerUriBuilder.buildUssdCheckBalanceUri()
        assertEquals("tel:*99*3%23", uri)
        val rawUssd = DialerUriBuilder.USSD_CHECK_BALANCE
        assertEquals("*99*3#", rawUssd)
        val digits = rawUssd.filter { it.isDigit() }
        assertEquals("993", digits)
        org.junit.Assert.assertTrue(digits.all { it == '9' || it == '3' })
    }

    @Test
    fun ussdDirectMobile_identicalUriForVariousValidNumberFormats() {
        val expected = "tel:*99*1*1*9876543210*1*1%23"

        assertEquals(expected, DialerUriBuilder.buildValidatedUssdDirectMobileUri("9876543210", 1L))
        assertEquals(expected, DialerUriBuilder.buildValidatedUssdDirectMobileUri("+91 98765 43210", 1L))
        assertEquals(expected, DialerUriBuilder.buildValidatedUssdDirectMobileUri("098765 43210", 1L))
        assertEquals(expected, DialerUriBuilder.buildValidatedUssdDirectMobileUri("919876543210", 1L))
    }

    @Test
    fun ussdDirectMobile_invalidInputs_produceNull() {
        org.junit.Assert.assertNull(DialerUriBuilder.buildValidatedUssdDirectMobileUri("98765", 1L)) // short number
        org.junit.Assert.assertNull(DialerUriBuilder.buildValidatedUssdDirectMobileUri("5123456789", 1L)) // starts with 5
        org.junit.Assert.assertNull(DialerUriBuilder.buildValidatedUssdDirectMobileUri("9876543210", 0L)) // amount 0
        org.junit.Assert.assertNull(DialerUriBuilder.buildValidatedUssdDirectMobileUri("9876543210", -5L)) // negative amount
    }

    @Test
    fun ivrString_forSameInputs_preservesPhase1String() {
        val expectedIvr = "tel:08045163666,,1,9876543210,,1,,1"

        val res1 = IvrDialStringBuilder.buildIvrDialString("9876543210", "1")
        org.junit.Assert.assertTrue(res1 is IvrDialResult.Success)
        assertEquals(expectedIvr, (res1 as IvrDialResult.Success).dialString)

        val res2 = IvrDialStringBuilder.buildIvrDialString("+91 98765 43210", "1")
        assertEquals(expectedIvr, (res2 as IvrDialResult.Success).dialString)

        val res3 = IvrDialStringBuilder.buildIvrDialString("098765 43210", "1")
        assertEquals(expectedIvr, (res3 as IvrDialResult.Success).dialString)

        val res4 = IvrDialStringBuilder.buildIvrDialString("919876543210", "1")
        assertEquals(expectedIvr, (res4 as IvrDialResult.Success).dialString)
    }
}
