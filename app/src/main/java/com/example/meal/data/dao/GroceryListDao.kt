package com.example.meal.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.meal.data.model.GroceryListEntity
import com.example.meal.data.model.GroceryListItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GroceryListDao {

    @Query("SELECT * FROM grocery_lists WHERE mealPlanId = :mealPlanId ORDER BY weekNumber ASC")
    fun getListsForPlan(mealPlanId: Long): Flow<List<GroceryListEntity>>

    @Query("SELECT * FROM grocery_lists WHERE mealPlanId = :mealPlanId AND weekNumber = :weekNumber LIMIT 1")
    suspend fun getListForPlanAndWeekSync(mealPlanId: Long, weekNumber: Int): GroceryListEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroceryList(list: GroceryListEntity): Long

    @Update
    suspend fun updateGroceryList(list: GroceryListEntity)

    @Delete
    suspend fun deleteGroceryList(list: GroceryListEntity)

    // Items
    @Query("SELECT * FROM grocery_list_items WHERE groceryListId = :listId ORDER BY isPurchased ASC, categoryName ASC, itemName ASC")
    fun getItemsForList(listId: Long): Flow<List<GroceryListItemEntity>>

    @Query("SELECT * FROM grocery_list_items WHERE groceryListId = :listId ORDER BY categoryName ASC, itemName ASC")
    suspend fun getItemsForListSync(listId: Long): List<GroceryListItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroceryItems(items: List<GroceryListItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroceryItem(item: GroceryListItemEntity): Long

    @Update
    suspend fun updateGroceryItem(item: GroceryListItemEntity)

    @Delete
    suspend fun deleteGroceryItem(item: GroceryListItemEntity)

    @Query("DELETE FROM grocery_list_items WHERE groceryListId = :listId")
    suspend fun deleteItemsForList(listId: Long)

    @Query("UPDATE grocery_list_items SET isPurchased = 0 WHERE groceryListId = :listId")
    suspend fun resetPurchasedForList(listId: Long)
}
