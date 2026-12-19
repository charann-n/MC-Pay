package com.mcpay.ui.myqr

import com.mcpay.data.UserSettings
import com.mcpay.domain.parseUpiQr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MyQrControllerTest {

    private var testScope: CoroutineScope? = null

    @After
    fun tearDown() {
        testScope?.cancel()
    }

    private fun createController(
        initialUpiId: String,
        generatedPayloads: MutableList<String> = mutableListOf(),
    ): MyQrController {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        testScope = scope
        val flow = MutableStateFlow(UserSettings(ownUpiId = initialUpiId))
        return MyQrController(
            settingsFlow = flow,
            scope = scope,
            qrGenerator = { payload, _ ->
                generatedPayloads.add(payload)
                null
            }
        )
    }

    @Test
    fun loadsValidNumberUpiId_extractsPhoneAndExposesCopy() = runBlocking {
        val payloads = mutableListOf<String>()
        val controller = createController("9876543210@ybl", payloads)
        delay(20)

        val state = controller.uiState.value
        assertTrue(state.isLoaded)
        assertTrue(state.hasValidUpiId)
        assertEquals("9876543210@ybl", state.upiId)
        assertEquals("+91 98765 43210", state.formattedPhone)
        assertEquals("upi://pay?pa=9876543210%40ybl&cu=INR", state.activePayload)
        assertEquals("9876543210@ybl", controller.copyUpiId())
        assertEquals(listOf("upi://pay?pa=9876543210%40ybl&cu=INR"), payloads)
    }

    @Test
    fun loadsValidNameUpiId_hasNoPhoneAndExposesCopy() = runBlocking {
        val controller = createController("merchant@icici")
        delay(20)

        val state = controller.uiState.value
        assertTrue(state.hasValidUpiId)
        assertNull(state.formattedPhone)
        assertEquals("merchant@icici", controller.copyUpiId())
    }

    @Test
    fun emptyOrInvalidUpiId_showsEmptyStateAndReturnsNullOnCopy() = runBlocking {
        val controller = createController("")
        delay(20)

        val state = controller.uiState.value
        assertTrue(state.isLoaded)
        assertFalse(state.hasValidUpiId)
        assertNull(state.basePayload)
        assertNull(controller.copyUpiId())
    }

    @Test
    fun fixedAmountFlow_openDismissShowAndToggleOff() = runBlocking {
        val payloads = mutableListOf<String>()
        val controller = createController("merchant@icici", payloads)
        delay(20)

        // Turning toggle ON opens sheet, toggle stays OFF until SHOW QR
        controller.onFixedAmountToggleChanged(true)
        assertTrue(controller.uiState.value.showAmountSheet)
        assertFalse(controller.uiState.value.isFixedAmountOn)
        assertFalse(controller.uiState.value.canShowSheetQr)

        // Typing "250.50" enables SHOW QR
        "250.50".forEach { controller.onKeypadKey(it) }
        assertTrue(controller.uiState.value.canShowSheetQr)
        assertEquals(25050L, controller.uiState.value.sheetParsedPaise)

        // Dismissing sheet without SHOW QR keeps toggle OFF and amount null
        controller.onDismissAmountSheet()
        assertFalse(controller.uiState.value.showAmountSheet)
        assertFalse(controller.uiState.value.isFixedAmountOn)
        assertNull(controller.uiState.value.customAmountPaise)

        // Re-open, type 25000 (above payment cap, allowed on My QR!), and SHOW QR
        controller.onFixedAmountToggleChanged(true)
        "25000.50".forEach { controller.onKeypadKey(it) }
        controller.onShowQr()
        delay(20)

        val afterShow = controller.uiState.value
        assertFalse(afterShow.showAmountSheet)
        assertTrue(afterShow.isFixedAmountOn)
        assertEquals(2_500_050L, afterShow.customAmountPaise)
        assertEquals("upi://pay?pa=merchant%40icici&cu=INR&am=25000.50", afterShow.activePayload)

        val parsedBack = parseUpiQr(afterShow.activePayload!!)
        assertNotNull(parsedBack)
        assertEquals("merchant@icici", parsedBack?.upiId)
        assertEquals(2_500_050L, parsedBack?.expectedAmountPaise)

        // Turning toggle OFF clears custom amount and restores plain QR
        controller.onFixedAmountToggleChanged(false)
        delay(20)
        val afterOff = controller.uiState.value
        assertFalse(afterOff.isFixedAmountOn)
        assertNull(afterOff.customAmountPaise)
        assertEquals("upi://pay?pa=merchant%40icici&cu=INR", afterOff.activePayload)
    }
}
