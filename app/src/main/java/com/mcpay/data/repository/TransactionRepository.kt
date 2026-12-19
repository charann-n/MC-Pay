package com.mcpay.data.repository

import com.mcpay.data.db.Favourite
import com.mcpay.data.db.FavouriteDao
import com.mcpay.data.db.Transaction
import com.mcpay.data.db.TransactionDao
import kotlinx.coroutines.flow.Flow

/**
 * TransactionRepository: Manages transactional and favourite persistence in Room (Blueprint Section 8 & Phase 3 Spec Section 6).
 */
class TransactionRepository(
    private val transactionDao: TransactionDao,
    private val favouriteDao: FavouriteDao,
) {

    // ── Transactions ────────────────────────────────────────────────────────

    suspend fun insertTransaction(transaction: Transaction): Long {
        return transactionDao.insert(transaction)
    }

    suspend fun insertTransactions(transactions: List<Transaction>): List<Long> {
        return transactionDao.insertAll(transactions)
    }

    suspend fun updateTransaction(transaction: Transaction): Int {
        return transactionDao.update(transaction)
    }

    suspend fun getTransactionById(id: Long): Transaction? {
        return transactionDao.getById(id)
    }

    fun getTransactionByIdFlow(id: Long): Flow<Transaction?> {
        return transactionDao.getByIdFlow(id)
    }

    suspend fun markStalePendingAsUnknown(cutoffTimestamp: Long): Int {
        return transactionDao.markStalePendingAsUnknown(cutoffTimestamp)
    }

    suspend fun markStalePendingUssdAsUnknown(cutoffTimestamp: Long): Int {
        return transactionDao.markStalePendingUssdAsUnknown(cutoffTimestamp)
    }

    suspend fun markStalePendingIvrAsUnknown(cutoffTimestamp: Long): Int {
        return transactionDao.markStalePendingIvrAsUnknown(cutoffTimestamp)
    }

    fun getCountFlow(): Flow<Int> {
        return transactionDao.getCountFlow()
    }

    suspend fun getCount(): Int {
        return transactionDao.getCount()
    }

    fun getAllTransactionsFlow(): Flow<List<Transaction>> {
        return transactionDao.getAllFlow()
    }

    fun getRecentTransactionsFlow(limit: Int = 3): Flow<List<Transaction>> {
        return transactionDao.getRecentFlow(limit)
    }

    fun getTransactionsByKeyFlow(key: String): Flow<List<Transaction>> {
        return transactionDao.getTransactionsByKeyFlow(key)
    }

    suspend fun getTransactionsByKey(key: String): List<Transaction> {
        return transactionDao.getTransactionsByKey(key)
    }

    fun getTransactionsByPhoneFlow(phone: String): Flow<List<Transaction>> {
        return transactionDao.getTransactionsByPhoneFlow(phone)
    }

    suspend fun getTransactionsByPhone(phone: String): List<Transaction> {
        return transactionDao.getTransactionsByPhone(phone)
    }

    suspend fun deleteTestTransactions(): Int {
        return transactionDao.deleteTestTransactions()
    }

    suspend fun deleteAll(): Int {
        return transactionDao.deleteAll()
    }

    // ── Favourites ──────────────────────────────────────────────────────────

    suspend fun addFavourite(key: String): Long {
        return favouriteDao.insert(Favourite(payeeKey = key))
    }

    suspend fun removeFavourite(key: String): Int {
        return favouriteDao.deleteByKey(key)
    }

    fun isFavouriteFlow(key: String): Flow<Boolean> {
        return favouriteDao.isFavouriteFlow(key)
    }

    suspend fun isFavourite(key: String): Boolean {
        return favouriteDao.isFavourite(key)
    }

    fun getAllFavouritesFlow(): Flow<List<Favourite>> {
        return favouriteDao.getAllFlow()
    }

    suspend fun getAllFavourites(): List<Favourite> {
        return favouriteDao.getAll()
    }
}
