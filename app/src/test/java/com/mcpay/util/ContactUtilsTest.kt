package com.mcpay.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactUtilsTest {

    @Test
    fun getInitials_multiWordName_returnsFirstLetters() {
        assertEquals("AS", ContactUtils.getInitials("Aarav Sharma"))
        assertEquals("PS", ContactUtils.getInitials("Priya Singh"))
        assertEquals("JD", ContactUtils.getInitials("John Doe Junior"))
    }

    @Test
    fun getInitials_singleWordName_returnsTwoLettersIfAvailable() {
        assertEquals("PR", ContactUtils.getInitials("Priya"))
        assertEquals("A", ContactUtils.getInitials("A"))
    }

    @Test
    fun getInitials_phoneNumber_returnsDigits() {
        assertEquals("98", ContactUtils.getInitials("9876543210"))
    }

    @Test
    fun getFirstName_returnsFirstWord() {
        assertEquals("Aarav", ContactUtils.getFirstName("Aarav Sharma"))
        assertEquals("Priya", ContactUtils.getFirstName("Priya"))
        assertEquals("9876543210", ContactUtils.getFirstName("9876543210"))
    }

    @Test
    fun formatPhoneNumber_tenDigits_spaced() {
        assertEquals("98765 43210", ContactUtils.formatPhoneNumber("9876543210"))
    }

    @Test
    fun isPhoneNumber_validatesCorrectly() {
        assertTrue(ContactUtils.isPhoneNumber("9876543210"))
        assertTrue(ContactUtils.isPhoneNumber("+919876543210"))
        assertFalse(ContactUtils.isPhoneNumber("shop@okaxis"))
        assertFalse(ContactUtils.isPhoneNumber("123"))
    }

    @Test
    fun resolveDisplayName_withoutContext_fallsBackToNameOrKey() {
        // Fallback to payeeName if present
        assertEquals("Chai Point", ContactUtils.resolveDisplayName(null, "shop@okaxis", payeeName = "Chai Point"))
        assertEquals("Ramesh", ContactUtils.resolveDisplayName(null, "9876543210", payeeName = "Ramesh"))

        // Fallback to key/phone if payeeName is null
        assertEquals("shop@okaxis", ContactUtils.resolveDisplayName(null, "shop@okaxis", payeeName = null))
        assertEquals("98765 43210", ContactUtils.resolveDisplayName(null, "9876543210", payeeName = null))
    }

    @Test
    fun resolveDisplayName_upiIdKey_usesPayeeNameOrUpiId() {
        assertEquals("Rahul", ContactUtils.resolveDisplayName(null, "9876543210@ybl", payeeName = "Rahul"))
        assertEquals("9876543210@ybl", ContactUtils.resolveDisplayName(null, "9876543210@ybl", payeeName = null))
    }
}
