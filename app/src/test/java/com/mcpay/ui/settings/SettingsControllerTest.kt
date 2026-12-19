package com.mcpay.ui.settings

import com.mcpay.data.UserSettings
import com.mcpay.data.db.TransactionStatus
import com.mcpay.telephony.PaymentSessionState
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsControllerTest {

    private var testScope: CoroutineScope? = null

    @After
    fun tearDown() {
        testScope?.cancel()
    }

    private fun createHarness(
        initialSettings: UserSettings = UserSettings(
            bank = "Bank of Baroda",
            carrier = "Airtel",
            ownUpiId = "aarav@mcpay",
            isSetupCompleted = true,
        ),
        appVersion: String? = "0.2.0",
    ): Triple<SettingsController, MutableStateFlow<UserSettings>, MutableMap<String, Any>> {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        testScope = scope
        val flow = MutableStateFlow(initialSettings)
        val calls = mutableMapOf<String, Any>()
        val controller = SettingsController(
            settingsFlow = flow,
            updateBank = { newBank ->
                calls["bank"] = newBank
                flow.value = flow.value.copy(bank = newBank)
            },
            updateCarrier = { newCarrier ->
                calls["carrier"] = newCarrier
                flow.value = flow.value.copy(carrier = newCarrier)
            },
            updateOwnUpiId = { newUpi ->
                calls["upi"] = newUpi
                flow.value = flow.value.copy(ownUpiId = newUpi)
            },
            scope = scope,
            appVersionName = appVersion,
        )
        return Triple(controller, flow, calls)
    }

    @Test
    fun profileCard_whenUpiSet_usesUppercaseFirstLetterAndBankCarrierSubtitle() {
        val card = SettingsLogic.buildProfileCard(
            UserSettings(bank = "HDFC", carrier = "Jio", ownUpiId = " ramesh@okicici ")
        )
        assertEquals("ramesh@okicici", card.title)
        assertEquals("HDFC · Jio", card.subtitle)
        assertEquals("R", card.avatarLetter)
        assertTrue(card.isUpiSet)
    }

    @Test
    fun profileCard_whenUpiUnset_showsPromptAndQuestionAvatar() {
        val card = SettingsLogic.buildProfileCard(
            UserSettings(bank = "SBI", carrier = "Airtel", ownUpiId = "   ")
        )
        assertEquals("Add your UPI ID", card.title)
        assertEquals("SBI · Airtel", card.subtitle)
        assertEquals("?", card.avatarLetter)
        assertFalse(card.isUpiSet)
    }

    @Test
    fun validateOwnUpiId_acceptsValidAndRejectsMalformed() {
        val valid = SettingsLogic.validateAndNormalizeOwnUpiId("  Aarav.Mehta_1@OKAxis ")
        assertEquals(UpiValidationResult.Valid("aarav.mehta_1@okaxis"), valid)

        val badInputs = listOf("", "   ", "aarav", "@okaxis", "aarav@", "a@b@c", "a b@c", "a*b@c")
        badInputs.forEach { bad ->
            assertTrue("Expected Invalid for '$bad'", SettingsLogic.validateAndNormalizeOwnUpiId(bad) is UpiValidationResult.Invalid)
        }
    }

    @Test
    fun editOwnUpiFlow_invalidKeepsSheetWithError_validSavesAndCloses() = runBlocking {
        val (controller, _, calls) = createHarness()
        delay(20)

        controller.openEditOwnUpi()
        assertEquals(SettingsSheet.EditOwnUpi("aarav@mcpay", null), controller.uiState.value.activeSheet)

        controller.onOwnUpiInputChange("invalid_upi")
        controller.saveOwnUpiId()
        val errorSheet = controller.uiState.value.activeSheet as SettingsSheet.EditOwnUpi
        assertEquals(SettingsLogic.OWN_UPI_ERROR_MESSAGE, errorSheet.error)
        assertFalse(calls.containsKey("upi"))

        controller.onOwnUpiInputChange("NewUser@YBL")
        controller.saveOwnUpiId()
        delay(20)
        assertEquals(SettingsSheet.None, controller.uiState.value.activeSheet)
        assertEquals("newuser@ybl", calls["upi"])
        assertEquals("N", controller.uiState.value.profileCard.avatarLetter)
    }

    @Test
    fun carrierFlow_airtelClosesWithoutWarning_otherCarriersShowWarningSheet() = runBlocking {
        val (controller, _, calls) = createHarness(
            initialSettings = UserSettings(bank = "SBI", carrier = "Jio", ownUpiId = "u@sbi")
        )
        delay(20)

        // Switching to Airtel saves without warning sheet
        controller.openCarrierPicker()
        assertEquals(SettingsSheet.CarrierPicker("Jio"), controller.uiState.value.activeSheet)
        controller.selectCarrier("Airtel")
        controller.saveSelectedCarrier()
        delay(20)
        assertEquals("Airtel", calls["carrier"])
        assertEquals(SettingsSheet.None, controller.uiState.value.activeSheet)
        assertNull(controller.uiState.value.carrierWarningText)

        // Switching to Jio / Vi / BSNL / Other triggers warning sheet
        listOf("Jio", "Vi", "BSNL", "Other").forEach { carrier ->
            controller.openCarrierPicker()
            controller.selectCarrier(carrier)
            controller.saveSelectedCarrier()
            delay(20)
            assertEquals(carrier, calls["carrier"])
            val warningSheet = controller.uiState.value.activeSheet as? SettingsSheet.CarrierWarning
            assertTrue("Expected warning sheet for $carrier", warningSheet != null && warningSheet.carrier == carrier)
            assertTrue(warningSheet!!.warning.isNotBlank())
            controller.dismissSheet()
        }
    }

    @Test
    fun changeBankFlow_navigatesBetweenInstructionsAndPickerAndSavesBank() = runBlocking {
        val (controller, _, calls) = createHarness()
        delay(20)

        controller.openChangeBank()
        assertEquals(SettingsSheet.ChangeBankInstructions, controller.uiState.value.activeSheet)

        controller.proceedToBankPicker()
        assertEquals(SettingsSheet.BankPicker("Bank of Baroda"), controller.uiState.value.activeSheet)

        controller.backToChangeBankInstructions()
        assertEquals(SettingsSheet.ChangeBankInstructions, controller.uiState.value.activeSheet)

        controller.proceedToBankPicker()
        controller.selectBank("HDFC")
        controller.saveSelectedBank()
        delay(20)

        assertEquals(SettingsSheet.None, controller.uiState.value.activeSheet)
        assertEquals("HDFC", calls["bank"])
        assertEquals("HDFC · Airtel", controller.uiState.value.profileCard.subtitle)
    }

    @Test
    fun permissionsFormatting_preservesOrderAndStatusStrings() {
        val rows = listOf(
            SettingsLogic.formatPermissionRow("android.permission.CAMERA", "Camera", "Cannot scan QR", true),
            SettingsLogic.formatPermissionRow("android.permission.RECEIVE_SMS", "Receive SMS", "No SMS confirm", false),
            SettingsLogic.formatPermissionRow("android.permission.SYSTEM_ALERT_WINDOW", "Display over other apps", "No overlay", false, isSpecialOverlay = true),
        )

        assertEquals(3, rows.size)
        assertEquals("GRANTED", rows[0].statusLabel)
        assertEquals("Enabled", rows[0].detailText)
        assertTrue(rows[0].isGranted)

        assertEquals("NOT GRANTED", rows[1].statusLabel)
        assertEquals("No SMS confirm", rows[1].detailText)
        assertFalse(rows[1].isGranted)

        assertTrue(rows[2].isSpecialOverlay)
    }

    @Test
    fun versionHelper_formatsAccurately() {
        assertEquals("v1.0.4", SettingsLogic.formatVersionLabel("1.0.4"))
        assertEquals("v0.1.0", SettingsLogic.formatVersionLabel(null))
        assertEquals("v0.1.0", SettingsLogic.formatVersionLabel("  "))
    }

    @Test
    fun legacyOtherCarrierDisplay_andCustomBankPickerFlow() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val settingsFlow = MutableStateFlow(
            UserSettings(
                bank = "Bank of Baroda",
                carrier = "OTHER",
                customBanks = listOf("Yes Bank", "Federal Bank"),
            )
        )
        val controller = SettingsController(
            settingsFlow = settingsFlow,
            updateBank = {},
            updateCarrier = {},
            updateOwnUpiId = {},
            scope = scope,
        )
        delay(20)

        assertEquals("Not chosen", controller.uiState.value.carrierDisplay)
        controller.openCarrierPicker()
        val carrierSheet = controller.uiState.value.activeSheet as SettingsSheet.CarrierPicker
        assertEquals("", carrierSheet.selectedCarrier)

        val options = controller.uiState.value.bankOptions
        val builtInCount = SettingsLogic.supportedBanks.size
        assertEquals(listOf("Federal Bank", "Yes Bank"), options.drop(builtInCount))

        controller.openAddCustomBank()
        assertEquals(SettingsSheet.AddCustomBank, controller.uiState.value.activeSheet)
    }
}
