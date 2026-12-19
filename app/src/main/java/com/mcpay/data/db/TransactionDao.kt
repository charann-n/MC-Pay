package com.mcpay.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: Transaction): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(transactions: List<Transaction>): List<Long>

    @Update
    suspend fun update(transaction: Transaction): Int

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): Transaction?

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    fun getByIdFlow(id: Long): Flow<Transaction?>

    @Query("UPDATE transactions SET status = 'UNKNOWN' WHERE status = 'PENDING' AND timestamp < :cutoffTimestamp")
    suspend fun markStalePendingAsUnknown(cutoffTimestamp: Long): Int

    @Query("UPDATE transactions SET status = 'UNKNOWN' WHERE rail = 'USSD' AND status = 'PENDING' AND timestamp < :cutoffTimestamp")
    suspend fun markStalePendingUssdAsUnknown(cutoffTimestamp: Long): Int

    @Query("UPDATE transactions SET status = 'UNKNOWN' WHERE rail = 'IVR' AND status = 'PENDING' AND timestamp < :cutoffTimestamp")
    suspend fun markStalePendingIvrAsUnknown(cutoffTimestamp: Long): Int

    @Query("SELECT COUNT(*) FROM transactions")
    fun getCountFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun getCount(): Int

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun getAllFlow(): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentFlow(limit: Int = 3): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE payeeKey = :key ORDER BY timestamp DESC")
    fun getTransactionsByKeyFlow(key: String): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE payeeKey = :key ORDER BY timestamp DESC")
    suspend fun getTransactionsByKey(key: String): List<Transaction>

    @Query("SELECT * FROM transactions WHERE payeeKey = :phone OR payeePhone = :phone ORDER BY timestamp DESC")
    fun getTransactionsByPhoneFlow(phone: String): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE payeeKey = :phone OR payeePhone = :phone ORDER BY timestamp DESC")
    suspend fun getTransactionsByPhone(phone: String): List<Transaction>

    @Query("DELETE FROM transactions WHERE carrier = 'TEST'")
    suspend fun deleteTestTransactions(): Int

    @Query("DELETE FROM transactions")
    suspend fun deleteAll(): Int
}
