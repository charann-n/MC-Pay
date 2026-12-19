package com.mcpay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpiQrParserTest {

    @Test
    fun valid_withPayeeNameAndAmount_parsesCorrectly() {
        val qr = "upi://pay?pa=alice@okhdfcbank&pn=Alice%20Sharma&am=250.50&cu=INR"
        val result = parseUpiQr(qr)
        assertNotNull(result)
        assertEquals("alice@okhdfcbank", result!!.upiId)
        assertEquals("Alice Sharma", result.name)
        assertEquals(25050L, result.expectedAmountPaise)
        assertFalse(result.looksLikeMerchant)
    }

    @Test
    fun valid_withoutNameAndAmount_parsesCorrectly() {
        val qr = "upi://pay?pa=Bob99@ybl"
        val result = parseUpiQr(qr)
        assertNotNull(result)
        assertEquals("bob99@ybl", result!!.upiId) // Normalized to lowercase
        assertNull(result.name)
        assertNull(result.expectedAmountPaise)
        assertFalse(result.looksLikeMerchant)
    }

    @Test
    fun encodedCharacters_inNameAndUpiId_decodedProperly() {
        val qr = "upi://pay?pa=shop_1%40icici&pn=Green%20Grocery%20Store"
        val result = parseUpiQr(qr)
        assertNotNull(result)
        assertEquals("shop_1@icici", result!!.upiId)
        assertEquals("Green Grocery Store", result.name)
    }

    @Test
    fun missingPa_returnsNull() {
        val qr = "upi://pay?pn=Alice&am=100"
        assertNull(parseUpiQr(qr))
    }

    @Test
    fun badUpiId_containingAsterisk_returnsNull() {
        val qr = "upi://pay?pa=user*name@ybl"
        assertNull(parseUpiQr(qr))
    }

    @Test
    fun badUpiId_containingHash_returnsNull() {
        val qr = "upi://pay?pa=user#name@ybl"
        assertNull(parseUpiQr(qr))
    }

    @Test
    fun badUpiId_containingSpaces_returnsNull() {
        val qr = "upi://pay?pa=user%20name@ybl"
        assertNull(parseUpiQr(qr))
    }

    @Test
    fun badUpiId_missingAtOrMultipleAt_returnsNull() {
        assertNull(parseUpiQr("upi://pay?pa=justusername"))
        assertNull(parseUpiQr("upi://pay?pa=user@bank@handle"))
        assertNull(parseUpiQr("upi://pay?pa=@bank"))
        assertNull(parseUpiQr("upi://pay?pa=user@"))
    }

    @Test
    fun nonUpiText_returnsNull() {
        assertNull(parseUpiQr("https://example.com/pay"))
        assertNull(parseUpiQr("upi://other?pa=bob@ybl"))
        assertNull(parseUpiQr("random text with no upi scheme"))
        assertNull(parseUpiQr(""))
    }

    @Test
    fun amountParsing_exactPaiseWithoutFloats() {
        val r1 = parseUpiQr("upi://pay?pa=a@b&am=250.50")
        assertEquals(25050L, r1?.expectedAmountPaise)

        val r2 = parseUpiQr("upi://pay?pa=a@b&am=1")
        assertEquals(100L, r2?.expectedAmountPaise)

        val r3 = parseUpiQr("upi://pay?pa=a@b&am=0.5")
        assertEquals(50L, r3?.expectedAmountPaise)

        val r4 = parseUpiQr("upi://pay?pa=a@b&am=10.05")
        assertEquals(1005L, r4?.expectedAmountPaise)
    }

    @Test
    fun merchantStyleQr_flaggedCorrectly() {
        val qrWithMc = "upi://pay?pa=merchant@axis&mc=5411"
        assertTrue(parseUpiQr(qrWithMc)?.looksLikeMerchant == true)

        val qrWithTr = "upi://pay?pa=shop@icici&tr=TXN123456"
        assertTrue(parseUpiQr(qrWithTr)?.looksLikeMerchant == true)

        val qrWithTid = "upi://pay?pa=shop@icici&tid=TERM987"
        assertTrue(parseUpiQr(qrWithTid)?.looksLikeMerchant == true)
    }

    @Test
    fun nameLength_truncatedToMax60Characters() {
        val longName = "A".repeat(80)
        val qr = "upi://pay?pa=a@b&pn=$longName"
        val result = parseUpiQr(qr)
        assertEquals(60, result?.name?.length)
        assertEquals("A".repeat(60), result?.name)
    }
}
