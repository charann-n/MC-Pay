package com.mcpay.domain

import com.mcpay.data.db.Favourite
import com.mcpay.data.db.Transaction

data class RawContactItem(
    val name: String,
    val rawNumber: String,
)

data class ContactRowModel(
    val name: String,
    val cleanPhone: String,
    val displayPhone: String,
)

data class RecentPersonModel(
    val name: String,
    val cleanPhone: String,
    val displayPhone: String,
    val timestamp: Long,
)

/**
 * Pure business logic for the To Contact screen (UI_REDESIGN_SPEC.md §5.2).
 * Contains no Android types.
 */
object ContactFunnelLogic {

    /**
     * Normalizes an Indian mobile phone number:
     * - Strips spaces, dashes, brackets
     * - Strips leading +91, 91 (when 12 digits), or leading 0 (when 11 digits)
     * - Returns valid 10-digit number starting 6-9, or null if invalid.
     */
    fun normalizeIndianMobile(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return IvrDialStringBuilder.cleanAndValidateNumber(raw).getOrNull()
    }

    /**
     * Formats 10-digit phone number as "+91 98765 43210".
     */
    fun formatDisplayPhoneNumber(cleanPhone: String): String {
        return if (cleanPhone.length == 10) {
            "+91 ${cleanPhone.substring(0, 5)} ${cleanPhone.substring(5)}"
        } else {
            cleanPhone
        }
    }

    /**
     * Takes raw contact (name, rawNumber) items, normalizes mobile numbers,
     * removes duplicates (one row per distinct normalized number per contact name),
     * and sorts alphabetically by name (case-insensitive), then by number.
     */
    fun buildContactRows(rawContacts: List<RawContactItem>): List<ContactRowModel> {
        val seenPairs = mutableSetOf<Pair<String, String>>()
        val rows = mutableListOf<ContactRowModel>()

        for (item in rawContacts) {
            val cleanName = item.name.trim().ifEmpty { "Unknown" }
            val cleanPhone = normalizeIndianMobile(item.rawNumber) ?: continue

            val dedupeKey = Pair(cleanName.lowercase(), cleanPhone)
            if (seenPairs.add(dedupeKey)) {
                rows.add(
                    ContactRowModel(
                        name = cleanName,
                        cleanPhone = cleanPhone,
                        displayPhone = formatDisplayPhoneNumber(cleanPhone)
                    )
                )
            }
        }

        return rows.sortedWith(
            compareBy<ContactRowModel>({ it.name.lowercase() }, { it.cleanPhone })
        )
    }

    fun matchesContact(row: ContactRowModel, query: String): Boolean {
        return matchesContact(query = query, name = row.name, number = row.cleanPhone)
    }

    /**
     * Checks if a contact row matches the search query:
     * - Empty query matches everything.
     * - Case-insensitive name contains.
     * - For digits in query: ignores spaces, dashes, leading +91 or 0,
     *   and matches 3 or more digits anywhere inside the phone number.
     */
    fun matchesContact(query: String, name: String, number: String): Boolean {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) return true

        // 1. Name match (case-insensitive contains)
        if (name.contains(trimmedQuery, ignoreCase = true)) {
            return true
        }

        // 2. Number match
        var cleanQuery = trimmedQuery.replace(Regex("[\\s\\-\\(\\)]"), "")
        if (cleanQuery.startsWith("+91")) {
            cleanQuery = cleanQuery.removePrefix("+91")
        } else if (cleanQuery.startsWith("+")) {
            cleanQuery = cleanQuery.removePrefix("+")
        }
        if (cleanQuery.startsWith("0") && cleanQuery.length > 1) {
            cleanQuery = cleanQuery.removePrefix("0")
        }

        val digitsOnly = cleanQuery.filter { it.isDigit() }
        if (digitsOnly.length >= 3 && number.contains(digitsOnly)) {
            return true
        }

        return false
    }

    /**
     * Extracts the last distinct people paid, newest first:
     * - Only transactions whose payee is a 10-digit phone number (skips UPI-ID payees).
     * - Returns up to [max] distinct people.
     * - Attaches name if known (from payeeName or optional contact lookup).
     */
    fun buildRecentPeople(
        transactions: List<Transaction>,
        max: Int = 3,
        contactNameLookup: ((cleanPhone: String) -> String?)? = null
    ): List<RecentPersonModel> {
        val seenPhones = mutableSetOf<String>()
        val result = mutableListOf<RecentPersonModel>()

        val sorted = transactions.sortedByDescending { it.timestamp }

        for (tx in sorted) {
            val target = tx.payeePhone ?: tx.payeeKey
            val cleanPhone = normalizeIndianMobile(target) ?: continue

            if (seenPhones.add(cleanPhone)) {
                val displayPhone = formatDisplayPhoneNumber(cleanPhone)
                val lookedUpName = contactNameLookup?.invoke(cleanPhone)
                val displayName = when {
                    !lookedUpName.isNullOrBlank() -> lookedUpName
                    !tx.payeeName.isNullOrBlank() &&
                        tx.payeeName != cleanPhone &&
                        tx.payeeName != displayPhone -> tx.payeeName
                    else -> displayPhone
                }

                result.add(
                    RecentPersonModel(
                        name = displayName,
                        cleanPhone = cleanPhone,
                        displayPhone = displayPhone,
                        timestamp = tx.timestamp
                    )
                )

                if (result.size >= max) break
            }
        }

        return result
    }

    /**
     * Keeps only favourites whose key is a 10-digit phone number.
     */
    fun filterFavouritesForContactScreen(favourites: List<Favourite>): List<Favourite> {
        return favourites.filter { fav ->
            normalizeIndianMobile(fav.payeeKey) != null
        }
    }
}
