package com.mcpay.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.mcpay.domain.RawContactItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * In-memory repository for querying phone contacts via [ContactsContract.CommonDataKinds.Phone].
 *
 * Strict Privacy guarantees (UI_REDESIGN_SPEC.md §5.2 / Step U3.3):
 * - Queries run strictly on [Dispatchers.IO].
 * - Reads DISPLAY_NAME_PRIMARY and NUMBER.
 * - Results are held ONLY in memory (inMemoryCache).
 * - NEVER written to disk, Room, SharedPreferences, DataStore, or logs.
 */
class ContactsRepository(
    private val context: Context,
) {
    // In-memory cache while screen is open
    @Volatile
    private var inMemoryCache: List<RawContactItem>? = null

    fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun getContacts(forceRefresh: Boolean = false): List<RawContactItem> {
        if (!hasContactsPermission()) {
            inMemoryCache = emptyList()
            return emptyList()
        }

        if (!forceRefresh && inMemoryCache != null) {
            return inMemoryCache!!
        }

        return withContext(Dispatchers.IO) {
            val contacts = mutableListOf<RawContactItem>()
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )

            try {
                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    projection,
                    null,
                    null,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY + " ASC"
                )?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                    val numberIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)

                    while (cursor.moveToNext()) {
                        val name = if (nameIndex >= 0) cursor.getString(nameIndex) ?: "" else ""
                        val number = if (numberIndex >= 0) cursor.getString(numberIndex) ?: "" else ""
                        if (number.isNotBlank()) {
                            contacts.add(RawContactItem(name = name, rawNumber = number))
                        }
                    }
                }
            } catch (_: SecurityException) {
                return@withContext emptyList<RawContactItem>()
            } catch (_: Exception) {
                return@withContext emptyList<RawContactItem>()
            }

            inMemoryCache = contacts
            contacts
        }
    }

    fun clearCache() {
        inMemoryCache = null
    }

    /**
     * For unit test verification or explicit cache inspection.
     */
    fun getCachedContacts(): List<RawContactItem>? = inMemoryCache
}
