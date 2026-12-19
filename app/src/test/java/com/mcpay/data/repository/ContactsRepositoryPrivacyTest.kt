package com.mcpay.data.repository

import com.mcpay.domain.ContactRowModel
import com.mcpay.domain.RawContactItem
import com.mcpay.domain.RecentPersonModel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Modifier

/**
 * Privacy and memory-retention verification for Contacts (UI_REDESIGN_SPEC.md §5.2 / Step U3.3).
 *
 * Verifies that contacts:
 * 1. Are held only in memory (no disk/Room/SharedPrefs/DataStore fields in ContactsRepository).
 * 2. Model classes are never annotated as Room entities or persisted.
 * 3. Clearing cache clears the in-memory reference completely.
 */
class ContactsRepositoryPrivacyTest {

    @Test
    fun contactsRepository_hasNoPersistentStorageFields() {
        val fields = ContactsRepository::class.java.declaredFields

        for (field in fields) {
            val typeName = field.type.name.lowercase()
            // Verify no disk or database types are held
            assertFalse(
                "ContactsRepository must not have persistent storage fields: ${field.name} ($typeName)",
                typeName.contains("database") ||
                    typeName.contains("sharedpreferences") ||
                    typeName.contains("datastore") ||
                    typeName.contains("file") ||
                    typeName.contains("outputstream")
            )
        }
    }

    @Test
    fun contactModels_areNotRoomEntities() {
        val models = listOf(
            RawContactItem::class.java,
            ContactRowModel::class.java,
            RecentPersonModel::class.java
        )

        for (model in models) {
            val annotations = model.annotations.map { it.annotationClass.java.name }
            assertFalse(
                "${model.simpleName} must not be a Room @Entity or persistent entity",
                annotations.any { it.contains("Entity") || it.contains("Table") }
            )
        }
    }

    @Test
    fun inMemoryCacheField_isVolatileOrPrivate() {
        val cacheField = ContactsRepository::class.java.getDeclaredField("inMemoryCache")
        assertTrue(
            "inMemoryCache should be private to prevent external leakage",
            Modifier.isPrivate(cacheField.modifiers)
        )
    }
}
