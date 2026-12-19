package com.mcpay.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavouriteDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(favourite: Favourite): Long

    @Query("DELETE FROM favourites WHERE payeeKey = :key")
    suspend fun deleteByKey(key: String): Int

    @Query("SELECT EXISTS(SELECT 1 FROM favourites WHERE payeeKey = :key)")
    fun isFavouriteFlow(key: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM favourites WHERE payeeKey = :key)")
    suspend fun isFavourite(key: String): Boolean

    @Query("SELECT * FROM favourites")
    fun getAllFlow(): Flow<List<Favourite>>

    @Query("SELECT * FROM favourites")
    suspend fun getAll(): List<Favourite>
}
