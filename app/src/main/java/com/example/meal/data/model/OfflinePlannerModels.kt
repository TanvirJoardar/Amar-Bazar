package com.example.meal.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "curry_fish_mappings")
data class CurryFishMappingEntity(
    @PrimaryKey val curryFoodId: Long,
    val allowedFishIdsJson: String = "[]",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "offline_meal_plan_cache")
data class OfflineMealPlanCacheEntity(
    @PrimaryKey val id: Long = 1L,
    val planType: String,
    val startDate: String,
    val endDate: String,
    val dalMin: Int,
    val saladProb: Double,
    val maxAttempts: Int,
    val planJson: String,
    val warningsJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis()
)
