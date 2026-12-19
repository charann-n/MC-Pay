package com.mcpay.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

object ContactUtils {

    // Thread-safe in-memory cache for resolved contact names
    private val nameCache = ConcurrentHashMap<String, String>()

    /**
     * Resolves contact display name if READ_CONTACTS permission is granted.
     * Uses memory cache first to avoid repeated ContentResolver queries.
     * Returns the contact name, or formattedPhoneNumber if not found / permission missing.
     */
    fun resolveContactName(context: Context, phoneNumber: String): String {
        val cleanPhone = phoneNumber.trim()
        nameCache[cleanPhone]?.let { return it }

        val resolved = queryContactNameInternal(context, cleanPhone)
        nameCache[cleanPhone] = resolved
        return resolved
    }

    /**
     * Coroutine version to safely look up contact name outside the UI thread.
     */
    suspend fun resolveContactNameAsync(context: Context, phoneNumber: String): String = withContext(Dispatchers.IO) {
        resolveContactName(context, phoneNumber)
    }

    /**
     * Checks if a key represents a 10-digit Indian phone number (starts with 6-9).
     */
    fun isPhoneNumber(key: String): Boolean {
        val trimmed = key.trim()
        if (trimmed.contains('@')) return false
        val digits = trimmed.filter { it.isDigit() }
        val tenDigits = when {
            digits.length == 12 && digits.startsWith("91") -> digits.substring(2)
            digits.length == 11 && digits.startsWith("0") -> digits.substring(1)
            else -> digits
        }
        return tenDigits.length == 10 && tenDigits[0] in '6'..'9'
    }

    /**
     * Resolves display name per Phase 3 display-name rule everywhere names are shown:
     * - phone-contact name only if the key is a phone number
     * - else the QR payeeName
     * - else the UPI ID (or formatted phone number)
     */
    fun resolveDisplayName(
        context: Context?,
        payeeKey: String,
        payeeName: String? = null,
        payeePhone: String? = null,
    ): String {
        if (isPhoneNumber(payeeKey)) {
            if (context != null) {
                val contactName = queryContactNameIfFound(context, payeeKey)
                if (contactName != null) {
                    return contactName
                }
            }
            if (!payeeName.isNullOrBlank()) {
                return payeeName.trim()
            }
            return formatPhoneNumber(payeeKey)
        } else {
            if (!payeeName.isNullOrBlank()) {
                return payeeName.trim()
            }
            return payeeKey.trim()
        }
    }

    private fun queryContactNameIfFound(context: Context, phoneNumber: String): String? {
        val cleanPhone = phoneNumber.trim()
        val cached = nameCache[cleanPhone]
        if (cached != null) {
            if (cached != formatPhoneNumber(cleanPhone) && cached != cleanPhone) {
                return cached
            }
        }

        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) return null

        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(cleanPhone)
        )
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
                    if (nameIdx != -1) {
                        val name = cursor.getString(nameIdx)?.trim()
                        if (!name.isNullOrEmpty()) {
                            nameCache[cleanPhone] = name
                            name
                        } else null
                    } else null
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun queryContactNameInternal(context: Context, phoneNumber: String): String {
        val found = queryContactNameIfFound(context, phoneNumber)
        return found ?: formatPhoneNumber(phoneNumber)
    }

    /**
     * Formats 10-digit number (e.g. "9876543210" -> "98765 43210")
     */
    fun formatPhoneNumber(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        return if (digits.length == 10) {
            "${digits.substring(0, 5)} ${digits.substring(5)}"
        } else {
            rawPhone
        }
    }

    /**
     * Extracts 1-2 letter initials from a display name or phone number.
     * "Aarav Sharma" -> "AS", "Priya" -> "PR", "9999999999" -> "99"
     */
    fun getInitials(nameOrPhone: String): String {
        val trimmed = nameOrPhone.trim()
        if (trimmed.isEmpty()) return "?"

        val words = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            words.size >= 2 -> {
                val first = words[0].first().uppercaseChar()
                val second = words[1].first().uppercaseChar()
                "$first$second"
            }
            words.size == 1 && words[0].length >= 2 -> {
                if (words[0].all { it.isDigit() }) {
                    words[0].take(2)
                } else {
                    val first = words[0][0].uppercaseChar()
                    val second = words[0][1].uppercaseChar()
                    if (first.isLetter() && second.isLetter()) "$first$second" else "$first"
                }
            }
            else -> trimmed.take(1).uppercase()
        }
    }

    /**
     * Returns the first name from a full name (e.g. "Aarav Sharma" -> "Aarav").
     */
    fun getFirstName(nameOrPhone: String): String {
        val trimmed = nameOrPhone.trim()
        val firstWord = trimmed.split(Regex("\\s+")).firstOrNull() ?: trimmed
        return if (firstWord.length > 12) firstWord.take(10) + "…" else firstWord
    }
}
