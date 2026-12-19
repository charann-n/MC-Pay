package com.mcpay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DialIntentBuilderTest {

    @Test
    fun ussdDirectMobile_forStandardNumberAndAmount1_producesExactSpec() {
        val specResult = DialIntentBuilder.buildUssdDirectMobileIntentSpec("9876543210", 1L)
        assertTrue(specResult.isSuccess)
        val spec = specResult.getOrThrow()

        // Action check
        assertEquals("android.intent.action.DIAL", spec.action)

        // Exact launched data string check
        val expectedData = "tel:*99*1*1*9876543210*1*1%23"
        assertEquals(expectedData, spec.dataString)

        // Decoded string checks
        val decoded = DialIntentBuilder.decodeDataString(spec.dataString)
        assertEquals("tel:*99*1*1*9876543210*1*1#", decoded)
        assertEquals("*99*1*1*9876543210*1*1#", decoded.removePrefix("tel:"))

        // Negative assertions
        assertFalse("Must not contain %25 (double-encoded %)", spec.dataString.contains("%25"))
        assertFalse("Must not contain duplicate tel: prefix", spec.dataString.contains("tel:tel:"))
        assertFalse("Must not contain spaces", spec.dataString.contains(" "))
        assertTrue("Must end with %23", spec.dataString.endsWith("%23"))
    }

    @Test
    fun ussdDirectMobile_forAmount250_producesExactSpec() {
        val specResult = DialIntentBuilder.buildUssdDirectMobileIntentSpec("9876543210", 250L)
        assertTrue(specResult.isSuccess)
        val spec = specResult.getOrThrow()

        assertEquals("android.intent.action.DIAL", spec.action)
        assertEquals("tel:*99*1*1*9876543210*250*1%23", spec.dataString)

        val decoded = DialIntentBuilder.decodeDataString(spec.dataString)
        assertEquals("*99*1*1*9876543210*250*1#", decoded.removePrefix("tel:"))

        assertFalse(spec.dataString.contains("%25"))
        assertFalse(spec.dataString.contains("tel:tel:"))
        assertFalse(spec.dataString.contains(" "))
        assertTrue(spec.dataString.endsWith("%23"))
    }

    @Test
    fun ussdDirectMobile_for12DigitNumberStarting91_normalizesAndProducesExactSpec() {
        val specResult = DialIntentBuilder.buildUssdDirectMobileIntentSpec("919876543210", 1L)
        assertTrue(specResult.isSuccess)
        val spec = specResult.getOrThrow()

        assertEquals("android.intent.action.DIAL", spec.action)
        assertEquals("tel:*99*1*1*9876543210*1*1%23", spec.dataString)

        val decoded = DialIntentBuilder.decodeDataString(spec.dataString)
        assertEquals("*99*1*1*9876543210*1*1#", decoded.removePrefix("tel:"))

        assertFalse(spec.dataString.contains("%25"))
        assertFalse(spec.dataString.contains("tel:tel:"))
        assertFalse(spec.dataString.contains(" "))
        assertTrue(spec.dataString.endsWith("%23"))
    }

    @Test
    fun ussdDirectMobile_forFormattedNumbers_producesIdenticalSpec() {
        val formats = listOf(
            "+91 98765 43210",
            "+91-98765-43210",
            "09876543210",
            " 9876543210 "
        )
        for (raw in formats) {
            val spec = DialIntentBuilder.buildUssdDirectMobileIntentSpec(raw, 1L).getOrThrow()
            assertEquals("tel:*99*1*1*9876543210*1*1%23", spec.dataString)
            assertFalse(spec.dataString.contains("%25"))
            assertFalse(spec.dataString.contains("tel:tel:"))
            assertFalse(spec.dataString.contains(" "))
            assertTrue(spec.dataString.endsWith("%23"))
        }
    }

    @Test
    fun ivrPayment_producesExactSpecWithUnencodedCommas() {
        val specResult = DialIntentBuilder.buildIvrIntentSpec("9876543210", 1L)
        assertTrue(specResult.isSuccess)
        val spec = specResult.getOrThrow()

        assertEquals("android.intent.action.DIAL", spec.action)
        val expectedData = "tel:08045163666,,1,9876543210,,1,,1"
        assertEquals(expectedData, spec.dataString)

        // Commas must remain unencoded (not %2C)
        assertFalse("Commas must not be percent-encoded as %2C", spec.dataString.contains("%2C", ignoreCase = true))
        assertFalse("Must not contain %25", spec.dataString.contains("%25"))
        assertFalse("Must not contain tel:tel:", spec.dataString.contains("tel:tel:"))
        assertFalse("Must not contain spaces", spec.dataString.contains(" "))
    }

    @Test
    fun ivrPayment_withAmount250And12DigitNumber_producesExactSpec() {
        val specResult = DialIntentBuilder.buildIvrIntentSpec("919876543210", 250L)
        assertTrue(specResult.isSuccess)
        val spec = specResult.getOrThrow()

        assertEquals("android.intent.action.DIAL", spec.action)
        val expectedData = "tel:08045163666,,1,9876543210,,250,,1"
        assertEquals(expectedData, spec.dataString)
        assertFalse(spec.dataString.contains("%2C", ignoreCase = true))
    }

    @Test
    fun ussdCheckBalance_producesExactSpec() {
        val spec = DialIntentBuilder.buildUssdCheckBalanceIntentSpec()
        assertEquals("android.intent.action.DIAL", spec.action)
        assertEquals("tel:*99*3%23", spec.dataString)
        assertEquals("*99*3#", DialIntentBuilder.decodeDataString(spec.dataString).removePrefix("tel:"))
    }

    @Test
    fun ussdSendToUpiId_producesExactSpec() {
        val spec = DialIntentBuilder.buildUssdSendToUpiIdIntentSpec()
        assertEquals("android.intent.action.DIAL", spec.action)
        assertEquals("tel:*99*1*3%23", spec.dataString)
        assertEquals("*99*1*3#", DialIntentBuilder.decodeDataString(spec.dataString).removePrefix("tel:"))
    }

    @Test
    fun ussdDeregister_producesExactSpec() {
        val spec = DialIntentBuilder.buildUssdDeregisterIntentSpec()
        assertEquals("android.intent.action.DIAL", spec.action)
        assertEquals("tel:*99%23", spec.dataString)
        assertEquals("*99#", DialIntentBuilder.decodeDataString(spec.dataString).removePrefix("tel:"))
    }

    @Test
    fun ivrHelpline_producesExactSpec() {
        val spec = DialIntentBuilder.buildIvrHelplineIntentSpec()
        assertEquals("android.intent.action.DIAL", spec.action)
        assertEquals("tel:08045163666", spec.dataString)
    }

    @Test
    fun preDialPrompts_matchRequiredInstructionsAndButton() {
        val ivr = DialIntentBuilder.buildPreDialPrompt(PreDialPromptKind.IVR)
        assertEquals("Open dialer", ivr.buttonText)
        assertEquals(
            "Press the green call button. When that call ends, the bank calls you back: press 1, then type your UPI PIN. Come back here and confirm.",
            ivr.message
        )

        val direct = DialIntentBuilder.buildPreDialPrompt(PreDialPromptKind.USSD_DIRECT_MOBILE)
        assertEquals("Open dialer", direct.buttonText)
        assertEquals(
            "Press call. Type your UPI PIN in the box. Come back here and confirm.",
            direct.message
        )

        val upiId = DialIntentBuilder.buildPreDialPrompt(PreDialPromptKind.USSD_UPI_ID)
        assertEquals("Open dialer", upiId.buttonText)
        assertEquals(
            "UPI ID copied. Press call. In the box: paste the UPI ID, enter the amount, 1, then your PIN. Come back here and confirm.",
            upiId.message
        )
    }

    @Test
    fun everyDialSpecBuilder_usesActionCallWithPermission_andActionDialWithoutPermission() {
        val fiveFlowsWithPermission = listOf(
            DialIntentBuilder.buildIvrIntentSpec("9876543210", 100L, hasCallPermission = true).getOrThrow(),
            DialIntentBuilder.buildUssdDirectMobileIntentSpec("9876543210", 100L, hasCallPermission = true).getOrThrow(),
            DialIntentBuilder.buildUssdSendToUpiIdIntentSpec(hasCallPermission = true),
            DialIntentBuilder.buildUssdCheckBalanceIntentSpec(hasCallPermission = true),
            DialIntentBuilder.buildUssdDeregisterIntentSpec(hasCallPermission = true),
        )
        fiveFlowsWithPermission.forEach { spec ->
            assertEquals("android.intent.action.CALL", spec.action)
        }

        val fiveFlowsWithoutPermission = listOf(
            DialIntentBuilder.buildIvrIntentSpec("9876543210", 100L, hasCallPermission = false).getOrThrow(),
            DialIntentBuilder.buildUssdDirectMobileIntentSpec("9876543210", 100L, hasCallPermission = false).getOrThrow(),
            DialIntentBuilder.buildUssdSendToUpiIdIntentSpec(hasCallPermission = false),
            DialIntentBuilder.buildUssdCheckBalanceIntentSpec(hasCallPermission = false),
            DialIntentBuilder.buildUssdDeregisterIntentSpec(hasCallPermission = false),
        )
        fiveFlowsWithoutPermission.forEach { spec ->
            assertEquals("android.intent.action.DIAL", spec.action)
        }
    }

    @Test
    fun fiveFlows_rawCodesAndTelUriParts_endWithHashAndContainNoDoubleEncoding() {
        val ivrCode = DialIntentBuilder.buildRawIvrCode("9876543210", 1L).getOrThrow()
        val ussdDirectCode = DialIntentBuilder.buildRawUssdDirectMobileCode("9876543210", 1L).getOrThrow()
        val ussdUpiCode = DialIntentBuilder.RAW_USSD_SEND_TO_UPI_ID
        val checkBalanceCode = DialIntentBuilder.RAW_USSD_CHECK_BALANCE
        val changeBankCode = DialIntentBuilder.RAW_USSD_DEREGISTER

        // All USSD raw codes end with literal '#'
        for (ussdCode in listOf(ussdDirectCode, ussdUpiCode, checkBalanceCode, changeBankCode)) {
            assertTrue("Raw code must end with #: $ussdCode", ussdCode.endsWith("#"))
            val parts = DialIntentBuilder.buildTelUriParts(ussdCode)
            assertTrue("uri.toString() must end with %23: ${parts.uriString}", parts.uriString.endsWith("%23"))
            assertFalse("uri.toString() must not contain %25: ${parts.uriString}", parts.uriString.contains("%25"))
            assertTrue("schemeSpecificPart must end with #: ${parts.schemeSpecificPart}", parts.schemeSpecificPart.endsWith("#"))
        }

        val ivrParts = DialIntentBuilder.buildTelUriParts(ivrCode)
        assertEquals("08045163666,,1,9876543210,,1,,1", ivrParts.schemeSpecificPart)
        assertFalse(ivrParts.uriString.contains("%25"))
        assertEquals("tel:08045163666%2C%2C1%2C9876543210%2C%2C1%2C%2C1", ivrParts.uriString)
        assertEquals("tel:*99*1*1*9876543210*1*1%23", DialIntentBuilder.buildTelUriParts(ussdDirectCode).uriString)
        assertEquals("tel:*99*1*3%23", DialIntentBuilder.buildTelUriParts(ussdUpiCode).uriString)
        assertEquals("tel:*99*3%23", DialIntentBuilder.buildTelUriParts(checkBalanceCode).uriString)
        assertEquals("tel:*99%23", DialIntentBuilder.buildTelUriParts(changeBankCode).uriString)
    }
}
