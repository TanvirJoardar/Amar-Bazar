package com.example.meal.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "grocery_lists",
    foreignKeys = [
        ForeignKey(
            entity = MealPlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["mealPlanId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("mealPlanId"), Index(value = ["mealPlanId", "weekNumber"], unique = true)]
)
data class GroceryListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mealPlanId: Long,
    val weekNumber: Int,        // 0 = full monthly list, 1..5 = weekly list
    val startDate: String,
    val endDate: String,
    val isMonthlyList: Boolean,
    val servings: Int = 4,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "grocery_list_items",
    foreignKeys = [
        ForeignKey(
            entity = GroceryListEntity::class,
            parentColumns = ["id"],
            childColumns = ["groceryListId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = IngredientEntity::class,
            parentColumns = ["id"],
            childColumns = ["ingredientId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("groceryListId"), Index("ingredientId")]
)
data class GroceryListItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val groceryListId: Long,
    val ingredientId: Long? = null,
    val itemName: String,
    val categoryName: String = "সাধারণ",
    val quantity: Double,
    val unit: String,
    val isPurchased: Boolean = false,
    val isCustom: Boolean = false
)

object AiConnectionStatus {
    const val UNVERIFIED = "UNVERIFIED"
    const val VERIFIED = "VERIFIED"
    const val FAILED = "FAILED"
}

@Entity(tableName = "ai_configuration")
data class AiConfigurationEntity(
    @PrimaryKey val id: Long = 1L,
    val provider: String = "google_ai_studio",
    val selectedModel: String = "gemini-2.5-flash",
    val encryptedApiKeyReference: String = "",
    val lastConnectionStatus: String = AiConnectionStatus.UNVERIFIED,
    val lastStatusMessage: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)
