package com.mcpay.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RailCompatibilityGateTest {

    private val numberStyleUpi = "9999999999@ybl"
    private val nameStyleUpi = "shop@okaxis"

    // ── Airtel ──────────────────────────────────────────────────────────────

    @Test
    fun airtel_withNumberStyleUpi_allowsUssdWithoutWarning() {
        val result = RailCompatibilityGate.gate("Airtel", numberStyleUpi)
        assertTrue(result is GateResult.Allow)
        val allow = result as GateResult.Allow
        assertEquals(GateRail.USSD, allow.rail)
        assertNull(allow.warning)
    }

    @Test
    fun airtel_withNameStyleUpi_allowsUssdWithoutWarning() {
        val result = RailCompatibilityGate.gate("Airtel", nameStyleUpi)
        assertTrue(result is GateResult.Allow)
        val allow = result as GateResult.Allow
        assertEquals(GateRail.USSD, allow.rail)
        assertNull(allow.warning)
    }

    // ── Jio ─────────────────────────────────────────────────────────────────

    @Test
    fun jio_withNumberStyleUpi_allowsIvrWithExtractedNumber() {
        val result = RailCompatibilityGate.gate("Jio", numberStyleUpi)
        assertTrue(result is GateResult.Allow)
        val allow = result as GateResult.Allow
        assertEquals(GateRail.IVR("9999999999"), allow.rail)
        assertNull(allow.warning)
    }

    @Test
    fun jio_withNameStyleUpi_blocksWithExplanation() {
        val result = RailCompatibilityGate.gate("Jio", nameStyleUpi)
        assertTrue(result is GateResult.Block)
        val block = result as GateResult.Block
        assertTrue(block.reason.contains("Jio does not support USSD"))
    }

    // ── Vi ──────────────────────────────────────────────────────────────────

    @Test
    fun vi_withNumberStyleUpi_allowsUssdWithUntestedWarning() {
        val result = RailCompatibilityGate.gate("Vi", numberStyleUpi)
        assertTrue(result is GateResult.Allow)
        val allow = result as GateResult.Allow
        assertEquals(GateRail.USSD, allow.rail)
        assertEquals("Not tested on your carrier", allow.warning)
    }

    @Test
    fun vi_withNameStyleUpi_allowsUssdWithUntestedWarning() {
        val result = RailCompatibilityGate.gate("Vi", nameStyleUpi)
        assertTrue(result is GateResult.Allow)
        val allow = result as GateResult.Allow
        assertEquals(GateRail.USSD, allow.rail)
        assertEquals("Not tested on your carrier", allow.warning)
    }

    // ── BSNL ────────────────────────────────────────────────────────────────

    @Test
    fun bsnl_withNumberStyleUpi_allowsUssdWithUntestedWarning() {
        val result = RailCompatibilityGate.gate("BSNL", numberStyleUpi)
        assertTrue(result is GateResult.Allow)
        val allow = result as GateResult.Allow
        assertEquals(GateRail.USSD, allow.rail)
        assertEquals("Not tested on your carrier", allow.warning)
    }

    @Test
    fun bsnl_withNameStyleUpi_allowsUssdWithUntestedWarning() {
        val result = RailCompatibilityGate.gate("BSNL", nameStyleUpi)
        assertTrue(result is GateResult.Allow)
        val allow = result as GateResult.Allow
        assertEquals(GateRail.USSD, allow.rail)
        assertEquals("Not tested on your carrier", allow.warning)
    }

    // ── Other ───────────────────────────────────────────────────────────────

    @Test
    fun other_withNumberStyleUpi_allowsUssdWithWarning() {
        val result = RailCompatibilityGate.gate("Other", numberStyleUpi)
        assertTrue(result is GateResult.Allow)
        val allow = result as GateResult.Allow
        assertEquals(GateRail.USSD, allow.rail)
        assertEquals("Not tested on your carrier", allow.warning)
    }

    @Test
    fun other_withNameStyleUpi_allowsUssdWithWarning() {
        val result = RailCompatibilityGate.gate("Other", nameStyleUpi)
        assertTrue(result is GateResult.Allow)
        val allow = result as GateResult.Allow
        assertEquals(GateRail.USSD, allow.rail)
        assertEquals("Not tested on your carrier", allow.warning)
    }

    @Test
    fun unknownCarrier_defaultsToOtherRules() {
        val result = RailCompatibilityGate.gate("RandomTelecom", nameStyleUpi)
        assertTrue(result is GateResult.Allow)
        val allow = result as GateResult.Allow
        assertEquals(GateRail.USSD, allow.rail)
        assertEquals("Not tested on your carrier", allow.warning)
    }
}
