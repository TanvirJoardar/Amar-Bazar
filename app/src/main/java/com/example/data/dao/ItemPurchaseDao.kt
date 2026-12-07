package com.example.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.ItemPurchaseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ItemPurchaseDao {
    @Query("SELECT * FROM item_purchases WHERE itemId = :itemId ORDER BY date ASC, id ASC")
    fun getPurchasesForItem(itemId: Long): Flow<List<ItemPurchaseEntity>>

    @Query("SELECT * FROM item_purchases WHERE itemId = :itemId ORDER BY date ASC, id ASC")
    suspend fun getPurchasesForItemSync(itemId: Long): List<ItemPurchaseEntity>

    @Query("SELECT * FROM item_purchases WHERE monthKey = :monthKey ORDER BY date ASC, id ASC")
    fun getPurchasesForMonth(monthKey: String): Flow<List<ItemPurchaseEntity>>

    @Query("SELECT * FROM item_purchases WHERE monthKey = :monthKey ORDER BY date ASC, id ASC")
    suspend fun getPurchasesForMonthSync(monthKey: String): List<ItemPurchaseEntity>

    @Query("SELECT * FROM item_purchases ORDER BY id ASC")
    suspend fun getAllPurchasesSync(): List<ItemPurchaseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchase(purchase: ItemPurchaseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchases(purchases: List<ItemPurchaseEntity>)

    @Delete
    suspend fun deletePurchase(purchase: ItemPurchaseEntity)

    @Query("DELETE FROM item_purchases WHERE itemId = :itemId")
    suspend fun deletePurchasesForItem(itemId: Long)

    @Query("DELETE FROM item_purchases WHERE monthKey = :monthKey")
    suspend fun deletePurchasesForMonth(monthKey: String)

    @Query("DELETE FROM item_purchases")
    suspend fun deleteAllPurchases()
}
