package com.mcpay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PaymentAmountLimitTest {

    @Test
    fun constant_isTenThousand() {
        assertEquals(10_000L, MAX_PAYMENT_RUPEES)
    }

    @Test
    fun validatePaymentAmount_checksBoundaries() {
        assertEquals(AmountCheck.Zero, validatePaymentAmount(0L))
        assertEquals(AmountCheck.Zero, validatePaymentAmount(-5L))
        assertEquals(AmountCheck.Valid, validatePaymentAmount(1L))
        assertEquals(AmountCheck.Valid, validatePaymentAmount(10_000L))
        assertEquals(AmountCheck.TooLarge, validatePaymentAmount(10_001L))
        assertEquals(AmountCheck.TooLarge, validatePaymentAmount(150_000L))
    }

    @Test
    fun formatCapLabel_returnsExactIndianGroupedLabel() {
        assertEquals("MAX ₹10,000 PER PAYMENT", formatCapLabel())
    }

    @Test
    fun formatIndianNumber_groupsDigitsCorrectly() {
        assertEquals("0", formatIndianNumber(0L))
        assertEquals("999", formatIndianNumber(999L))
        assertEquals("1,000", formatIndianNumber(1000L))
        assertEquals("10,000", formatIndianNumber(10_000L))
        assertEquals("1,00,000", formatIndianNumber(100_000L))
        assertEquals("12,34,567", formatIndianNumber(1_234_567L))
    }

    @Test
    fun dialBuilders_rejectAmount10001AndAccept10000() {
        assertTrue(DialIntentBuilder.buildIvrIntentSpec("9876543210", 10_000L).isSuccess)
        assertTrue(DialIntentBuilder.buildIvrIntentSpec("9876543210", 10_001L).isFailure)
        assertTrue(DialIntentBuilder.buildUssdDirectMobileIntentSpec("9876543210", 10_000L).isSuccess)
        assertTrue(DialIntentBuilder.buildUssdDirectMobileIntentSpec("9876543210", 10_001L).isFailure)
        assertTrue(IvrDialStringBuilder.cleanAndValidateAmount("10000").isSuccess)
        assertTrue(IvrDialStringBuilder.cleanAndValidateAmount("10001").isFailure)
    }

    @Test
    fun paymentCode_hasNoOtherNumericAmountLimitLiterals() {
        val candidates = listOf(
            File("src/main/java/com/mcpay"),
            File("app/src/main/java/com/mcpay")
        )
        val rootDir = candidates.firstOrNull { it.exists() && it.isDirectory }
            ?: error("Could not locate src/main/java/com/mcpay from ${File(".").absolutePath}")

        val paymentFilesToAudit = listOf(
            "telephony/PaymentStarter.kt",
            "domain/DialIntentBuilder.kt",
            "domain/DialerUriBuilder.kt",
            "domain/IvrDialStringBuilder.kt",
            "domain/PayFunnelReducers.kt",
            "ui/noir/screens/NoirAmountScreen.kt",
            "ui/noir/screens/NoirConfirmSheet.kt",
            "ui/noir/screens/NoirScannerScreen.kt",
        )

        val forbiddenPatterns = listOf("100000", "100_000", "MAX_AMOUNT_DIGITS")

        for (relPath in paymentFilesToAudit) {
            val file = File(rootDir, relPath)
            assertTrue("Expected payment file to exist: $relPath", file.exists())
            val content = file.readText()
            for (forbidden in forbiddenPatterns) {
                assertFalse(
                    "File $relPath must not contain ad-hoc limit '$forbidden'; use MAX_PAYMENT_RUPEES / validatePaymentAmount instead.",
                    content.contains(forbidden)
                )
            }
        }
    }
}
