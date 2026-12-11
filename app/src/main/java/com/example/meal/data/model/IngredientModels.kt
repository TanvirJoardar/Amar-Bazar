package com.example.meal.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "ingredients",
    indices = [Index(value = ["name"], unique = true)]
)
data class IngredientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String = "সাধারণ",
    val defaultUnit: String = "গ্রাম"
)

@Entity(
    tableName = "food_item_ingredients",
    foreignKeys = [
        ForeignKey(
            entity = FoodItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["foodItemId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = IngredientEntity::class,
            parentColumns = ["id"],
            childColumns = ["ingredientId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("foodItemId"), Index("ingredientId")]
)
data class FoodItemIngredientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val foodItemId: Long,
    val ingredientId: Long,
    val quantity: Double,
    val unit: String
)

data class FoodRecipeIngredient(
    val relationId: Long,
    val foodItemId: Long,
    val ingredientId: Long,
    val ingredientName: String,
    val ingredientCategory: String,
    val quantity: Double,
    val unit: String
)
