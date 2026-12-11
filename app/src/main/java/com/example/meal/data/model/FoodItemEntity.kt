package com.example.meal.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object FoodType {
    const val BREAKFAST_SHORT = "BREAKFAST_SHORT"
    const val BREAKFAST_NORMAL = "BREAKFAST_NORMAL"
    const val BREAKFAST_LAZY = "BREAKFAST_LAZY"
    const val BREAKFAST_SPECIAL = "BREAKFAST_SPECIAL"
    const val BHORTA = "BHORTA"
    const val DAL = "DAL"
    const val VEGETABLE_FRY = "VEGETABLE_FRY"
    const val CURRY = "CURRY"
    const val FISH = "FISH"
    const val MEAT = "MEAT"
    const val EGG = "EGG"
    const val SALAD = "SALAD"
    const val EXTRA = "EXTRA"
    const val CUSTOM = "CUSTOM"
}

@Entity(
    tableName = "food_items",
    foreignKeys = [
        ForeignKey(
            entity = FoodCategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("categoryId"), Index("foodType"), Index("isActive")]
)
data class FoodItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val categoryId: Long,
    val foodType: String = FoodType.CUSTOM,
    val isVegetarian: Boolean = true,
    val containsFish: Boolean = false,
    val containsMeat: Boolean = false,
    val containsEgg: Boolean = false,
    val isBhorta: Boolean = false,
    val isDal: Boolean = false,
    val isSkinFry: Boolean = false,
    val isActive: Boolean = true,
    val itemCode: String = ""
)
