package com.example.meal.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

object MealSlot {
    const val BREAKFAST = "BREAKFAST"
    const val LUNCH = "LUNCH"
    const val ANY = "ANY"
}

object CategoryType {
    const val BREAKFAST_SHORT = "BREAKFAST_SHORT"
    const val BREAKFAST_NORMAL = "BREAKFAST_NORMAL"
    const val BREAKFAST_LAZY = "BREAKFAST_LAZY"
    const val BREAKFAST_SPECIAL = "BREAKFAST_SPECIAL"
    const val LUNCH_SHORT = "LUNCH_SHORT"
    const val LUNCH_VEGETABLE = "LUNCH_VEGETABLE"
    const val LUNCH_CURRY = "LUNCH_CURRY"
    const val LUNCH_PROTEIN = "LUNCH_PROTEIN"
    const val LUNCH_MEAT = "LUNCH_MEAT"
    const val LUNCH_EGG = "LUNCH_EGG"
    const val LUNCH_FISH = "LUNCH_FISH"
    const val LUNCH_DAL = "LUNCH_DAL"
    const val LUNCH_EXTRA = "LUNCH_EXTRA"
    const val CUSTOM = "CUSTOM"
}

@Entity(tableName = "food_categories")
data class FoodCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val categoryType: String = CategoryType.CUSTOM,
    val mealSlot: String = MealSlot.ANY,
    val sortOrder: Int = 0,
    val isActive: Boolean = true
)
