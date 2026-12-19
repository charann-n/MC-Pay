package com.mcpay.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mcpay.domain.BankAndCarrierRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mcpay_settings")

data class UserSettings(
    val bank: String = "Bank of Baroda",
    val carrier: String = "Airtel",
    val ownUpiId: String = "",
    val isSetupCompleted: Boolean = false,
    val customBanks: List<String> = emptyList(),
    val originalVolume: Int = -1,
)

class SettingsRepository(private val context: Context) {

    companion object {
        val KEY_BANK = stringPreferencesKey("bank")
        val KEY_CARRIER = stringPreferencesKey("carrier")
        val KEY_OWN_UPI_ID = stringPreferencesKey("own_upi_id")
        val KEY_SETUP_COMPLETED = booleanPreferencesKey("is_setup_completed")
        val KEY_CUSTOM_BANKS = stringSetPreferencesKey("custom_banks")
        val KEY_BANK_MIGRATED = booleanPreferencesKey("bank_migrated_v1")
        val KEY_ORIGINAL_VOLUME = intPreferencesKey("original_volume")

        val SUPPORTED_BANKS: List<String> = BankAndCarrierRules.BUILT_IN_BANKS
        val SUPPORTED_CARRIERS: List<String> = BankAndCarrierRules.PICKER_CARRIERS
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { preferences ->
        val storedBank = preferences[KEY_BANK]
        val migratedBank = BankAndCarrierRules.migrateLegacyBankName(storedBank)
        val customBanks = (preferences[KEY_CUSTOM_BANKS] ?: emptySet())
            .toList()
            .sortedBy { it.lowercase() }
        UserSettings(
            bank = migratedBank,
            carrier = preferences[KEY_CARRIER] ?: "Airtel",
            ownUpiId = preferences[KEY_OWN_UPI_ID] ?: "",
            isSetupCompleted = preferences[KEY_SETUP_COMPLETED] ?: false,
            customBanks = customBanks,
            originalVolume = preferences[KEY_ORIGINAL_VOLUME] ?: -1,
        )
    }

    suspend fun migrateBankIfNeeded() {
        context.dataStore.edit { preferences ->
            if (preferences[KEY_BANK_MIGRATED] != true) {
                val raw = preferences[KEY_BANK]
                if (raw != null) {
                    preferences[KEY_BANK] = BankAndCarrierRules.migrateLegacyBankName(raw)
                }
                preferences[KEY_BANK_MIGRATED] = true
            }
        }
    }

    suspend fun saveSetup(bank: String, carrier: String, ownUpiId: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_BANK] = BankAndCarrierRules.migrateLegacyBankName(bank)
            preferences[KEY_CARRIER] = carrier
            preferences[KEY_OWN_UPI_ID] = ownUpiId
            preferences[KEY_SETUP_COMPLETED] = true
            preferences[KEY_BANK_MIGRATED] = true
        }
    }

    suspend fun updateBank(bank: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_BANK] = BankAndCarrierRules.migrateLegacyBankName(bank)
            preferences[KEY_BANK_MIGRATED] = true
        }
    }

    suspend fun addCustomBank(rawName: String): BankAndCarrierRules.CustomBankValidation {
        var validationResult: BankAndCarrierRules.CustomBankValidation =
            BankAndCarrierRules.CustomBankValidation.Invalid("Invalid bank name.")
        context.dataStore.edit { preferences ->
            val currentCustom = (preferences[KEY_CUSTOM_BANKS] ?: emptySet()).toList()
            val result = BankAndCarrierRules.validateCustomBankName(rawName, currentCustom)
            validationResult = result
            if (result is BankAndCarrierRules.CustomBankValidation.Valid) {
                preferences[KEY_CUSTOM_BANKS] = (currentCustom + result.normalizedName).toSet()
                preferences[KEY_BANK] = result.normalizedName
                preferences[KEY_BANK_MIGRATED] = true
            }
        }
        return validationResult
    }

    suspend fun updateCarrier(carrier: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_CARRIER] = carrier
        }
    }

    suspend fun updateOwnUpiId(ownUpiId: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_OWN_UPI_ID] = ownUpiId
        }
    }

    suspend fun saveOriginalVolume(volume: Int) {
        context.dataStore.edit { preferences ->
            preferences[KEY_ORIGINAL_VOLUME] = volume
        }
    }

    suspend fun clearOriginalVolume() {
        context.dataStore.edit { preferences ->
            preferences.remove(KEY_ORIGINAL_VOLUME)
        }
    }

    suspend fun resetSetup() {
        context.dataStore.edit { preferences ->
            preferences.clear()
        }
    }
}
