package com.mcpay.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

/**
 * Room migration test harness backed by exported schema JSON in app/schemas.
 *
 * Note: MIGRATION_1_2 and MIGRATION_2_3 are intentionally not tested here because
 * Room schema export was enabled starting at database version 3, so version 1 and
 * version 2 schema JSON files do not exist. When bumping to version 4+, add a new
 * migration test starting from version 3 (or later) using this harness.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val testDbName = "migration-test"

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    @Throws(IOException::class)
    fun openVersion3AndValidateSchema() {
        helper.createDatabase(testDbName, 3).apply {
            execSQL(
                """
                INSERT INTO transactions (
                    direction, rail, carrier, payeeKey, payeePhone, payeeUpiId, payeeName,
                    amountPaise, expectedAmountPaise, status, bankRefNo, timestamp, smsHash
                ) VALUES (
                    'SENT', 'IVR', 'Airtel', '9876543210', '9876543210', NULL, 'Test Payee',
                    10000, 10000, 'PENDING', NULL, 1700000000000, NULL
                )
                """.trimIndent()
            )
            execSQL(
                """
                INSERT INTO favourites (payeeKey) VALUES ('9876543210')
                """.trimIndent()
            )
            close()
        }

        helper.runMigrationsAndValidate(
            testDbName,
            3,
            true,
            AppDatabase.MIGRATION_1_2,
            AppDatabase.MIGRATION_2_3
        ).close()
    }
}
