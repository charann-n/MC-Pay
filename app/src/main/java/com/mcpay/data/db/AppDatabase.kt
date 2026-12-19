package com.mcpay.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class Converters {
    @TypeConverter
    fun fromDirection(value: TransactionDirection): String = value.name

    @TypeConverter
    fun toDirection(value: String): TransactionDirection = try {
        TransactionDirection.valueOf(value)
    } catch (_: Exception) {
        TransactionDirection.SENT
    }

    @TypeConverter
    fun fromRail(value: TransactionRail): String = value.name

    @TypeConverter
    fun toRail(value: String): TransactionRail = try {
        TransactionRail.valueOf(value)
    } catch (_: Exception) {
        TransactionRail.IVR
    }

    @TypeConverter
    fun fromStatus(value: TransactionStatus): String = value.name

    @TypeConverter
    fun toStatus(value: String): TransactionStatus = try {
        TransactionStatus.valueOf(value)
    } catch (_: Exception) {
        TransactionStatus.UNKNOWN
    }
}

@Database(
    entities = [Transaction::class, Favourite::class],
    version = 3,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao
    abstract fun favouriteDao(): FavouriteDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS favourites (payeePhone TEXT NOT NULL PRIMARY KEY)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Recreate transactions table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS transactions_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        direction TEXT NOT NULL,
                        rail TEXT NOT NULL,
                        carrier TEXT NOT NULL,
                        payeeKey TEXT NOT NULL,
                        payeePhone TEXT,
                        payeeUpiId TEXT,
                        payeeName TEXT,
                        amountPaise INTEGER,
                        expectedAmountPaise INTEGER,
                        status TEXT NOT NULL,
                        bankRefNo TEXT,
                        timestamp INTEGER NOT NULL,
                        smsHash TEXT
                    )
                """.trimIndent())

                // Copy existing transactions with backfill: payeeKey = payeePhone
                db.execSQL("""
                    INSERT INTO transactions_new (
                        id, direction, rail, carrier, payeeKey, payeePhone, payeeUpiId, payeeName,
                        amountPaise, expectedAmountPaise, status, bankRefNo, timestamp, smsHash
                    )
                    SELECT
                        id, direction, rail, carrier, payeePhone, payeePhone, payeeUpiId, NULL,
                        amountPaise, NULL, status, bankRefNo, timestamp, smsHash
                    FROM transactions
                """.trimIndent())

                db.execSQL("DROP TABLE transactions")
                db.execSQL("ALTER TABLE transactions_new RENAME TO transactions")

                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_bankRefNo ON transactions(bankRefNo)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_status ON transactions(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_timestamp ON transactions(timestamp)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_payeeKey ON transactions(payeeKey)")

                // 2. Recreate favourites table with payeeKey TEXT NOT NULL PRIMARY KEY
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS favourites_new (
                        payeeKey TEXT NOT NULL PRIMARY KEY
                    )
                """.trimIndent())

                db.execSQL("""
                    INSERT INTO favourites_new (payeeKey)
                    SELECT payeePhone FROM favourites
                """.trimIndent())

                db.execSQL("DROP TABLE favourites")
                db.execSQL("ALTER TABLE favourites_new RENAME TO favourites")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "mcpay.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
