package com.mcpay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BankAndCarrierRulesTest {

    @Test
    fun carrierPicker_containsFiveCarriers_withoutOther() {
        assertEquals(
            listOf("Airtel", "Jio", "Vi", "BSNL", "MTNL"),
            BankAndCarrierRules.PICKER_CARRIERS
        )
        assertFalse(BankAndCarrierRules.PICKER_CARRIERS.any { it.equals("Other", ignoreCase = true) })
    }

    @Test
    fun legacyOtherCarrier_isDetectedAndTreatedAsNotChosen() {
        assertTrue(BankAndCarrierRules.isLegacyOtherCarrier("OTHER"))
        assertTrue(BankAndCarrierRules.isLegacyOtherCarrier("other"))
        assertTrue(BankAndCarrierRules.carrierNeedsSelection("OTHER"))
        assertTrue(BankAndCarrierRules.carrierNeedsSelection(""))
        assertFalse(BankAndCarrierRules.carrierNeedsSelection("Airtel"))
        assertFalse(BankAndCarrierRules.carrierNeedsSelection("MTNL"))
    }

    @Test
    fun mtnlAndLegacyOther_routingMatchesUntestedUssdRules() {
        for (carrier in listOf("MTNL", "OTHER")) {
            val warning = carrierWarning(carrier)
            assertNotNull(warning)
            assertTrue(warning!!.contains("hasn't been tested on your carrier"))

            val balance = checkBalanceAvailability(carrier)
            assertTrue(balance.enabled)
            assertNull(balance.reason)
            assertNotNull(balance.warning)

            val gateName = RailCompatibilityGate.gate(carrier, "shop@okaxis")
            assertTrue(gateName is GateResult.Allow)
            assertEquals(GateRail.USSD, (gateName as GateResult.Allow).rail)
            assertEquals("Not tested on your carrier", gateName.warning)

            val options = payMethodOptions(carrier)
            val ussd = options.first { it.method == PayContactMethod.USSD }
            assertTrue(ussd.enabled)
            assertNotNull(ussd.warning)
        }
    }

    @Test
    fun customBankValidation_trimsCollapsesSpacesAndChecksLengthAndChars() {
        val valid = BankAndCarrierRules.validateCustomBankName("  Kotak   Mahindra & Co. - '24  ", emptyList())
        assertTrue(valid is BankAndCarrierRules.CustomBankValidation.Valid)
        assertEquals("Kotak Mahindra & Co. - '24", (valid as BankAndCarrierRules.CustomBankValidation.Valid).normalizedName)

        // Length bounds: 1 char rejected, 2 accepted, 40 accepted, 41 rejected
        assertTrue(BankAndCarrierRules.validateCustomBankName("A", emptyList()) is BankAndCarrierRules.CustomBankValidation.Invalid)
        assertTrue(BankAndCarrierRules.validateCustomBankName("AB", emptyList()) is BankAndCarrierRules.CustomBankValidation.Valid)
        assertTrue(BankAndCarrierRules.validateCustomBankName("A".repeat(40), emptyList()) is BankAndCarrierRules.CustomBankValidation.Valid)
        assertTrue(BankAndCarrierRules.validateCustomBankName("A".repeat(41), emptyList()) is BankAndCarrierRules.CustomBankValidation.Invalid)

        // Disallowed characters rejected
        assertTrue(BankAndCarrierRules.validateCustomBankName("Kotak@Bank", emptyList()) is BankAndCarrierRules.CustomBankValidation.Invalid)
        assertTrue(BankAndCarrierRules.validateCustomBankName("Bank/One", emptyList()) is BankAndCarrierRules.CustomBankValidation.Invalid)
    }

    @Test
    fun customBankValidation_rejectsCaseInsensitiveDuplicatesAndEnforcesMax20() {
        // Duplicate against built-in
        assertTrue(BankAndCarrierRules.validateCustomBankName("sbi", emptyList()) is BankAndCarrierRules.CustomBankValidation.Invalid)
        assertTrue(BankAndCarrierRules.validateCustomBankName("bank of baroda", emptyList()) is BankAndCarrierRules.CustomBankValidation.Invalid)

        // Duplicate against existing custom bank
        val existing = listOf("Kotak Mahindra")
        assertTrue(BankAndCarrierRules.validateCustomBankName("kotak mahindra", existing) is BankAndCarrierRules.CustomBankValidation.Invalid)

        // Max 20 custom banks
        val twentyBanks = (1..20).map { "Custom Bank $it" }
        val overLimit = BankAndCarrierRules.validateCustomBankName("Another Bank", twentyBanks)
        assertTrue(overLimit is BankAndCarrierRules.CustomBankValidation.Invalid)
    }

    @Test
    fun buildBankPickerList_placesCustomBanksSortedAZAfterBuiltIn() {
        val list = BankAndCarrierRules.buildBankPickerList(listOf("Yes Bank", "Federal Bank", "Canara Bank"))
        val builtInCount = BankAndCarrierRules.BUILT_IN_BANKS.size
        assertEquals(BankAndCarrierRules.BUILT_IN_BANKS, list.take(builtInCount))
        assertEquals(listOf("Canara Bank", "Federal Bank", "Yes Bank"), list.drop(builtInCount))
    }

    @Test
    fun migrateLegacyBankName_handlesEnumAndDisplayValues() {
        assertEquals("Bank of Baroda", BankAndCarrierRules.migrateLegacyBankName("BANK_OF_BARODA"))
        assertEquals("IDFC FIRST", BankAndCarrierRules.migrateLegacyBankName("IDFC_FIRST"))
        assertEquals("Axis", BankAndCarrierRules.migrateLegacyBankName("AXIS"))
        assertEquals("Other", BankAndCarrierRules.migrateLegacyBankName("OTHER"))
        assertEquals("Bank of Baroda", BankAndCarrierRules.migrateLegacyBankName(null))
        assertEquals("Bank of Baroda", BankAndCarrierRules.migrateLegacyBankName("   "))
        assertEquals("Kotak Mahindra", BankAndCarrierRules.migrateLegacyBankName("Kotak Mahindra"))
    }
}
