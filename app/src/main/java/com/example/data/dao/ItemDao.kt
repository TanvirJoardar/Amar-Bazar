package com.example.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.ItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ItemDao {
    @Query("SELECT * FROM items WHERE monthKey = :monthKey ORDER BY sortOrder ASC, id ASC")
    fun getItemsForMonth(monthKey: String): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE monthKey = :monthKey ORDER BY sortOrder ASC, id ASC")
    suspend fun getItemsForMonthSync(monthKey: String): List<ItemEntity>

    @Query("SELECT * FROM items ORDER BY id ASC")
    suspend fun getAllItemsSync(): List<ItemEntity>

    @Query("SELECT * FROM items WHERE id = :id LIMIT 1")
    suspend fun getItemById(id: Long): ItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: ItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<ItemEntity>)

    @Update
    suspend fun updateItem(item: ItemEntity)

    @Update
    suspend fun updateItems(items: List<ItemEntity>)

    @Delete
    suspend fun deleteItem(item: ItemEntity)

    @Query("DELETE FROM items WHERE monthKey = :monthKey")
    suspend fun deleteItemsForMonth(monthKey: String)

    @Query("DELETE FROM items")
    suspend fun deleteAllItems()
}
