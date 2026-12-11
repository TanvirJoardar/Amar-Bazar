package com.example.meal.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.meal.data.model.CurryFishMappingEntity
import com.example.meal.data.model.FoodCategoryEntity
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.FoodItemIngredientEntity
import com.example.meal.data.model.FoodRecipeIngredient
import com.example.meal.data.model.IngredientEntity
import com.example.meal.data.model.OfflineMealPlanCacheEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodDao {

    // Categories
    @Query("SELECT * FROM food_categories ORDER BY sortOrder ASC, id ASC")
    fun getAllCategories(): Flow<List<FoodCategoryEntity>>

    @Query("SELECT * FROM food_categories ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllCategoriesSync(): List<FoodCategoryEntity>

    @Query("SELECT COUNT(*) FROM food_categories")
    suspend fun getCategoryCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: FoodCategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<FoodCategoryEntity>): List<Long>

    @Update
    suspend fun updateCategory(category: FoodCategoryEntity)

    @Delete
    suspend fun deleteCategory(category: FoodCategoryEntity)

    // Food Items
    @Query("SELECT * FROM food_items ORDER BY categoryId ASC, id ASC")
    fun getAllFoodItems(): Flow<List<FoodItemEntity>>

    @Query("SELECT * FROM food_items ORDER BY categoryId ASC, id ASC")
    suspend fun getAllFoodItemsSync(): List<FoodItemEntity>

    @Query("SELECT * FROM food_items WHERE isActive = 1 ORDER BY categoryId ASC, id ASC")
    suspend fun getActiveFoodItemsSync(): List<FoodItemEntity>

    @Query("SELECT COUNT(*) FROM food_items WHERE categoryId = :categoryId")
    suspend fun getFoodCountForCategory(categoryId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoodItem(item: FoodItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoodItems(items: List<FoodItemEntity>): List<Long>

    @Update
    suspend fun updateFoodItem(item: FoodItemEntity)

    @Delete
    suspend fun deleteFoodItem(item: FoodItemEntity)

    @Query("UPDATE food_items SET categoryId = :newCategoryId WHERE categoryId = :oldCategoryId")
    suspend fun reassignCategory(oldCategoryId: Long, newCategoryId: Long)

    @Query("UPDATE food_items SET isActive = :isActive")
    suspend fun setAllFoodsActive(isActive: Boolean)

    // Curry <-> Fish Mappings
    @Query("SELECT * FROM curry_fish_mappings ORDER BY curryFoodId ASC")
    fun getAllCurryFishMappings(): Flow<List<CurryFishMappingEntity>>

    @Query("SELECT * FROM curry_fish_mappings ORDER BY curryFoodId ASC")
    suspend fun getAllCurryFishMappingsSync(): List<CurryFishMappingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCurryFishMapping(mapping: CurryFishMappingEntity)

    // Offline Meal Plan Cache
    @Query("SELECT * FROM offline_meal_plan_cache WHERE id = 1 LIMIT 1")
    fun getOfflineMealPlanCache(): Flow<OfflineMealPlanCacheEntity?>

    @Query("SELECT * FROM offline_meal_plan_cache WHERE id = 1 LIMIT 1")
    suspend fun getOfflineMealPlanCacheSync(): OfflineMealPlanCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOfflineMealPlanCache(cache: OfflineMealPlanCacheEntity)

    @Query("DELETE FROM offline_meal_plan_cache")
    suspend fun clearOfflineMealPlanCache()

    // Ingredients & Recipes
    @Query("SELECT * FROM ingredients ORDER BY name ASC")
    fun getAllIngredients(): Flow<List<IngredientEntity>>

    @Query("SELECT * FROM ingredients ORDER BY name ASC")
    suspend fun getAllIngredientsSync(): List<IngredientEntity>

    @Query("SELECT * FROM ingredients WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findIngredientByName(name: String): IngredientEntity?

    @Query("SELECT * FROM ingredients WHERE LOWER(name) = LOWER(:name) AND id != :excludeId LIMIT 1")
    suspend fun findIngredientByNameExcluding(name: String, excludeId: Long): IngredientEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIngredient(ingredient: IngredientEntity): Long

    @Update
    suspend fun updateIngredient(ingredient: IngredientEntity)

    @Delete
    suspend fun deleteIngredient(ingredient: IngredientEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoodItemIngredient(relation: FoodItemIngredientEntity): Long

    @Update
    suspend fun updateFoodItemIngredient(relation: FoodItemIngredientEntity)

    @Query("DELETE FROM food_item_ingredients WHERE id = :relationId")
    suspend fun deleteFoodItemIngredientById(relationId: Long)

    @Query("DELETE FROM food_item_ingredients WHERE foodItemId = :foodItemId")
    suspend fun deleteIngredientsForFood(foodItemId: Long)

    @Query(
        """
        SELECT fii.id AS relationId,
               fii.foodItemId AS foodItemId,
               fii.ingredientId AS ingredientId,
               ing.name AS ingredientName,
               ing.category AS ingredientCategory,
               fii.quantity AS quantity,
               fii.unit AS unit
        FROM food_item_ingredients fii
        INNER JOIN ingredients ing ON ing.id = fii.ingredientId
        ORDER BY fii.foodItemId ASC, fii.id ASC
        """
    )
    fun getAllRecipeIngredients(): Flow<List<FoodRecipeIngredient>>

    @Query(
        """
        SELECT fii.id AS relationId,
               fii.foodItemId AS foodItemId,
               fii.ingredientId AS ingredientId,
               ing.name AS ingredientName,
               ing.category AS ingredientCategory,
               fii.quantity AS quantity,
               fii.unit AS unit
        FROM food_item_ingredients fii
        INNER JOIN ingredients ing ON ing.id = fii.ingredientId
        ORDER BY fii.foodItemId ASC, fii.id ASC
        """
    )
    suspend fun getAllRecipeIngredientsSync(): List<FoodRecipeIngredient>
}
