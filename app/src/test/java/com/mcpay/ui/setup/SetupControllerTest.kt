package com.mcpay.ui.setup

import com.mcpay.ui.settings.SettingsLogic
import com.mcpay.ui.settings.UpiValidationResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupControllerTest {

    private var testScope: CoroutineScope? = null

    @After
    fun tearDown() {
        testScope?.cancel()
    }

    private data class SavedSetupPayload(
        val bank: String,
        val carrier: String,
        val ownUpiId: String,
        val isSetupCompleted: Boolean,
    )

    private fun createController(
        initialStep: Int = 1,
        initialBank: String = "",
        initialCarrier: String = "",
        initialOwnUpiId: String = "",
        onSaved: (SavedSetupPayload) -> Unit = {},
    ): SetupController {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        testScope = scope
        return SetupController(
            saveSetup = { bank, carrier, ownUpiId ->
                onSaved(
                    SavedSetupPayload(
                        bank = bank,
                        carrier = carrier,
                        ownUpiId = ownUpiId,
                        isSetupCompleted = true,
                    )
                )
            },
            scope = scope,
            initialStep = initialStep,
            initialBank = initialBank,
            initialCarrier = initialCarrier,
            initialOwnUpiId = initialOwnUpiId,
        )
    }

    @Test
    fun stepGating_enforcesRulesAcrossAllFiveSteps() {
        // Step 1 always allowed
        assertTrue(SetupLogic.canProceedFromStep(1, "", "", ""))

        // Step 2 requires both bank and carrier
        assertFalse(SetupLogic.canProceedFromStep(2, "", "", ""))
        assertFalse(SetupLogic.canProceedFromStep(2, "HDFC", "", ""))
        assertFalse(SetupLogic.canProceedFromStep(2, "", "Airtel", ""))
        assertTrue(SetupLogic.canProceedFromStep(2, "HDFC", "Airtel", ""))

        // Step 3 requires valid UPI ID
        assertFalse(SetupLogic.canProceedFromStep(3, "HDFC", "Airtel", ""))
        assertFalse(SetupLogic.canProceedFromStep(3, "HDFC", "Airtel", "alice"))
        assertTrue(SetupLogic.canProceedFromStep(3, "HDFC", "Airtel", "alice@hdfcbank"))

        // Step 4 and Step 5 always allow continuing
        assertTrue(SetupLogic.canProceedFromStep(4, "HDFC", "Airtel", "alice@hdfcbank"))
        assertTrue(SetupLogic.canProceedFromStep(5, "HDFC", "Airtel", "alice@hdfcbank"))
        assertFalse(SetupLogic.canProceedFromStep(6, "HDFC", "Airtel", "alice@hdfcbank"))
    }

    @Test
    fun upiValidationAndHandleSuggestions_workTogether() {
        val invalidInputs = listOf("", "   ", "9876543210", "@oksbi", "alice@", "a@b@c", "a b@oksbi", "a*b@oksbi")
        invalidInputs.forEach { bad ->
            assertTrue("Expected Invalid for '$bad'", SetupLogic.validateOwnUpiId(bad) is UpiValidationResult.Invalid)
        }

        val valid = SetupLogic.validateOwnUpiId("  Aarav_1.Pay@OKSBI ")
        assertEquals(UpiValidationResult.Valid("aarav_1.pay@oksbi"), valid)

        assertEquals("9876543210@barodampay", SetupLogic.applyHandleSuggestion("9876543210", "@barodampay"))
        assertEquals("alice@icici", SetupLogic.applyHandleSuggestion("alice@oldbank", "@icici"))
        assertEquals("alice@paytm", SetupLogic.applyHandleSuggestion("alice@", "@paytm"))
        assertEquals("@oksbi", SetupLogic.applyHandleSuggestion("", "@oksbi"))
        assertEquals(listOf("@barodampay", "@oksbi", "@okhdfcbank", "@icici", "@paytm"), SetupLogic.HANDLE_SUGGESTIONS)
    }

    @Test
    fun carrierWarning_allFiveCarriers_airtelNullOthersWarnAndKeepSelection() {
        val controller = createController(initialStep = 2, initialBank = "SBI")

        controller.selectCarrier("Airtel")
        assertEquals("Airtel", controller.uiState.value.selectedCarrier)
        assertNull(controller.uiState.value.carrierWarningSheet)
        assertTrue(controller.uiState.value.canGoNext)

        listOf("Jio", "Vi", "BSNL", "Other").forEach { carrier ->
            controller.selectCarrier(carrier)
            assertEquals(carrier, controller.uiState.value.selectedCarrier)
            val warning = controller.uiState.value.carrierWarningSheet
            assertNotNull("Expected warning sheet for $carrier", warning)
            assertEquals(carrier, warning!!.first)
            assertTrue(warning.second.isNotBlank())

            controller.dismissCarrierWarning()
            assertNull(controller.uiState.value.carrierWarningSheet)
            assertEquals(carrier, controller.uiState.value.selectedCarrier)
        }
    }

    @Test
    fun backAndNextNavigation_respectsBoundsAndStepGating() {
        val controller = createController()

        // Step 1 bounds on Back
        assertEquals(1, controller.uiState.value.currentStep)
        assertFalse(controller.uiState.value.canGoBack)
        controller.onBack()
        assertEquals(1, controller.uiState.value.currentStep)

        // Step 1 -> Step 2
        controller.onNext()
        assertEquals(2, controller.uiState.value.currentStep)
        assertEquals("STEP 2 OF 5", controller.uiState.value.stepLabel)
        assertEquals("Bank & Carrier", controller.uiState.value.stepTitle)
        assertTrue(controller.uiState.value.canGoBack)
        assertFalse(controller.uiState.value.canGoNext)

        // Cannot skip Step 2 while incomplete
        controller.onNext()
        assertEquals(2, controller.uiState.value.currentStep)

        controller.selectBank("ICICI")
        assertFalse(controller.uiState.value.canGoNext)
        controller.selectCarrier("Airtel")
        assertTrue(controller.uiState.value.canGoNext)

        // Step 2 -> Step 3
        controller.onNext()
        assertEquals(3, controller.uiState.value.currentStep)
        assertFalse(controller.uiState.value.canGoNext)
        assertNull(controller.uiState.value.upiValidationError)

        // Editing invalid text shows validation error and keeps Next disabled
        controller.onUpiInputChanged("9876543210")
        assertFalse(controller.uiState.value.canGoNext)
        assertEquals(SettingsLogic.OWN_UPI_ERROR_MESSAGE, controller.uiState.value.upiValidationError)

        controller.onNext()
        assertEquals(3, controller.uiState.value.currentStep)

        // Tapping handle chip makes UPI valid
        controller.onHandleSuggestionClicked("@icici")
        assertEquals("9876543210@icici", controller.uiState.value.ownUpiId)
        assertNull(controller.uiState.value.upiValidationError)
        assertTrue(controller.uiState.value.canGoNext)

        // Step 3 -> Step 4 (Permissions, always allowed even with all denied)
        controller.onNext()
        assertEquals(4, controller.uiState.value.currentStep)
        controller.updatePermissions(
            listOf(
                SettingsLogic.formatPermissionRow("p1", "Phone Calls", "Cannot call", isGranted = false),
                SettingsLogic.formatPermissionRow("p2", "Receive SMS", "No SMS confirm", isGranted = false),
            )
        )
        assertTrue(controller.uiState.value.canGoNext)

        // Step 4 -> Step 5 (Bounds on Next)
        controller.onNext()
        assertEquals(5, controller.uiState.value.currentStep)
        assertEquals("123Pay Activation", controller.uiState.value.stepTitle)
        controller.onNext()
        assertEquals(5, controller.uiState.value.currentStep)

        // Back steps down cleanly
        controller.onBack()
        assertEquals(4, controller.uiState.value.currentStep)
    }

    @Test
    fun finishSetup_savesAllFourValuesAndTriggersCallback() = runBlocking {
        var saved: SavedSetupPayload? = null
        var callbackInvoked = false
        val controller = createController(
            initialStep = 5,
            initialBank = "Bank of Baroda",
            initialCarrier = "Airtel",
            initialOwnUpiId = "Ramesh.Kumar@BarodaMPay",
            onSaved = { saved = it },
        )

        controller.finishSetup { callbackInvoked = true }
        delay(20)

        assertNotNull(saved)
        assertEquals("Bank of Baroda", saved!!.bank)
        assertEquals("Airtel", saved!!.carrier)
        assertEquals("ramesh.kumar@barodampay", saved!!.ownUpiId)
        assertTrue(saved!!.isSetupCompleted)
        assertTrue(callbackInvoked)
        assertFalse(controller.uiState.value.isSaving)
    }

    @Test
    fun finishSetup_incompleteOrInvalidDoesNotSave() = runBlocking {
        var saveCount = 0
        val controller = createController(
            initialStep = 5,
            initialBank = "Bank of Baroda",
            initialCarrier = "",
            initialOwnUpiId = "ramesh@sbi",
            onSaved = { saveCount++ },
        )

        controller.finishSetup { }
        delay(20)
        assertEquals(0, saveCount)
    }

    @Test
    fun legacyOtherInitialCarrier_isTreatedAsNotChosen_andCustomBankSelectsImmediately() {
        val controller = createController(
            initialStep = 2,
            initialBank = "SBI",
            initialCarrier = "OTHER",
        )
        assertEquals("", controller.uiState.value.selectedCarrier)
        assertFalse(controller.uiState.value.canGoNext)

        controller.openAddCustomBank()
        assertTrue(controller.uiState.value.showAddCustomBankSheet)

        controller.onCustomBankAdded("Kotak Mahindra")
        assertFalse(controller.uiState.value.showAddCustomBankSheet)
        assertEquals("Kotak Mahindra", controller.uiState.value.selectedBank)
        assertTrue(controller.uiState.value.bankOptions.contains("Kotak Mahindra"))
    }
}
