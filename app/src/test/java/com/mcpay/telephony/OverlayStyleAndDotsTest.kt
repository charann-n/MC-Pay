package com.mcpay.telephony

import org.junit.Assert.assertEquals
import org.junit.Test

class OverlayStyleAndDotsTest {

    @Test
    fun `overlay style tokens match noir palette`() {
        assertEquals(0xFF141416.toInt(), OverlayStyle.CARD_SURFACE_COLOR)
        assertEquals(0xFF2A2A2F.toInt(), OverlayStyle.BORDER_COLOR)
        assertEquals(0xFF34343B.toInt(), OverlayStyle.SHADOW_EDGE_COLOR)
        assertEquals(0xFFB9A7FF.toInt(), OverlayStyle.LAVENDER_ACCENT)
        assertEquals(0xFFFFFFFF.toInt(), OverlayStyle.TEXT_PRIMARY)
        assertEquals(0xFF8B8B93.toInt(), OverlayStyle.TEXT_MUTED)
        assertEquals(0xFFFFD36B.toInt(), OverlayStyle.AMBER_HINT)
        assertEquals(OverlayStyle.LAVENDER_ACCENT, OverlayStyle.DOT_ACTIVE_COLOR)
        assertEquals(OverlayStyle.BORDER_COLOR, OverlayStyle.DOT_UPCOMING_COLOR)
        assertEquals(6, OverlayStyle.CORNER_RADIUS_DP)
        assertEquals(1, OverlayStyle.BORDER_WIDTH_DP)
        assertEquals(5, OverlayStyle.DOT_COUNT)
        assertEquals(listOf(2_000L, 2_000L, 4_000L, 4_000L), OverlayStyle.STEP_DELAYS_MS)
    }

    @Test
    fun `overlayDotStates at start activates only first dot`() {
        assertEquals(
            listOf(true, false, false, false, false),
            OverlayStyle.overlayDotStates(0L)
        )
        assertEquals(
            listOf(true, false, false, false, false),
            OverlayStyle.overlayDotStates(-500L)
        )
        assertEquals(
            listOf(true, false, false, false, false),
            OverlayStyle.overlayDotStates(1_999L)
        )
    }

    @Test
    fun `overlayDotStates advances progressively through middle steps`() {
        assertEquals(
            listOf(true, true, false, false, false),
            OverlayStyle.overlayDotStates(2_000L)
        )
        assertEquals(
            listOf(true, true, true, false, false),
            OverlayStyle.overlayDotStates(4_000L)
        )
        assertEquals(
            listOf(true, true, true, true, false),
            OverlayStyle.overlayDotStates(8_000L)
        )
        assertEquals(
            listOf(true, true, true, true, false),
            OverlayStyle.overlayDotStates(11_999L)
        )
    }

    @Test
    fun `overlayDotStates reaches end and holds on last dot`() {
        val allActive = listOf(true, true, true, true, true)
        assertEquals(allActive, OverlayStyle.overlayDotStates(12_000L))
        assertEquals(allActive, OverlayStyle.overlayDotStates(25_000L))
        assertEquals(allActive, OverlayStyle.overlayDotStates(600_000L))
    }

    @Test
    fun `overlayStepIndex respects custom pause constants`() {
        val pauses = listOf(100L, 200L, 300L, 400L)
        assertEquals(0, OverlayStyle.overlayStepIndex(0L, pauses))
        assertEquals(1, OverlayStyle.overlayStepIndex(100L, pauses))
        assertEquals(2, OverlayStyle.overlayStepIndex(300L, pauses))
        assertEquals(3, OverlayStyle.overlayStepIndex(600L, pauses))
        assertEquals(4, OverlayStyle.overlayStepIndex(1_000L, pauses))
        assertEquals(4, OverlayStyle.overlayStepIndex(5_000L, pauses))
    }
}
