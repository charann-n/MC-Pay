package com.mcpay.domain

/**
 * Pure domain rules for carrier selection/legacy handling and custom bank management.
 */
object BankAndCarrierRules {

    const val LEGACY_CARRIER_OTHER = "OTHER"

    val PICKER_CARRIERS: List<String> = listOf(
        "Airtel",
        "Jio",
        "Vi",
        "BSNL",
        "MTNL",
    )

    val BUILT_IN_BANKS: List<String> = listOf(
        "Bank of Baroda",
        "SBI",
        "HDFC",
        "ICICI",
        "Axis",
        "IDFC FIRST",
        "Other",
    )

    const val MY_BANK_ISNT_LISTED = "My bank isn't listed"
    const val CUSTOM_BANK_FIELD_LABEL = "Bank name"
    const val CUSTOM_BANK_HINT = "Your bank must support UPI 123Pay."
    const val MAX_CUSTOM_BANKS = 20
    const val CUSTOM_BANK_MIN_LEN = 2
    const val CUSTOM_BANK_MAX_LEN = 40

    private val ALLOWED_BANK_CHARS_REGEX = Regex("^[\\p{L}\\p{N} &.\\-']+$")

    fun isLegacyOtherCarrier(carrier: String?): Boolean {
        return carrier?.trim()?.equals(LEGACY_CARRIER_OTHER, ignoreCase = true) == true
    }

    fun carrierNeedsSelection(carrier: String?): Boolean {
        return carrier.isNullOrBlank() || isLegacyOtherCarrier(carrier)
    }

    fun buildBankPickerList(customBanks: List<String>): List<String> {
        val sortedCustom = customBanks
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .filter { custom -> BUILT_IN_BANKS.none { it.equals(custom, ignoreCase = true) } }
            .sortedBy { it.lowercase() }
        return BUILT_IN_BANKS + sortedCustom
    }

    fun migrateLegacyBankName(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return "Bank of Baroda"
        return when (trimmed.uppercase()) {
            "BANK_OF_BARODA", "BOB" -> "Bank of Baroda"
            "SBI" -> "SBI"
            "HDFC" -> "HDFC"
            "ICICI" -> "ICICI"
            "AXIS" -> "Axis"
            "IDFC_FIRST", "IDFC FIRST", "IDFC" -> "IDFC FIRST"
            "OTHER" -> "Other"
            else -> trimmed
        }
    }

    sealed interface CustomBankValidation {
        data class Valid(val normalizedName: String) : CustomBankValidation
        data class Invalid(val error: String) : CustomBankValidation
    }

    fun validateCustomBankName(
        raw: String,
        existingCustomBanks: List<String>,
    ): CustomBankValidation {
        val normalized = raw.trim().replace(Regex("\\s+"), " ")
        if (existingCustomBanks.size >= MAX_CUSTOM_BANKS) {
            return CustomBankValidation.Invalid("You can add at most $MAX_CUSTOM_BANKS custom banks.")
        }
        if (normalized.length !in CUSTOM_BANK_MIN_LEN..CUSTOM_BANK_MAX_LEN) {
            return CustomBankValidation.Invalid(
                "Bank name must be $CUSTOM_BANK_MIN_LEN to $CUSTOM_BANK_MAX_LEN characters."
            )
        }
        if (!ALLOWED_BANK_CHARS_REGEX.matches(normalized)) {
            return CustomBankValidation.Invalid(
                "Use only letters, digits, spaces, and & . - '."
            )
        }
        val allExisting = BUILT_IN_BANKS + existingCustomBanks
        if (allExisting.any { it.equals(normalized, ignoreCase = true) }) {
            return CustomBankValidation.Invalid("This bank is already in the list.")
        }
        return CustomBankValidation.Valid(normalized)
    }
}
