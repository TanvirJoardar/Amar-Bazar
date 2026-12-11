package com.example.meal.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object MealPlanStatus {
    const val DRAFT = "DRAFT"
    const val VALIDATED = "VALIDATED"
    const val SAVED = "SAVED"
}

object MealPlanSource {
    const val AI = "AI"
    const val OFFLINE = "OFFLINE"
}

object DayValidationStatus {
    const val VALID = "VALID"
    const val INVALID = "INVALID"
    const val ACCEPTED = "ACCEPTED"
}

@Entity(
    tableName = "meal_plans",
    indices = [Index(value = ["month", "year"], unique = true)]
)
data class MealPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val month: Int,
    val year: Int,
    val status: String = MealPlanStatus.SAVED,
    val source: String = MealPlanSource.AI,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "meal_plan_days",
    foreignKeys = [
        ForeignKey(
            entity = MealPlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["mealPlanId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("mealPlanId"), Index("date")]
)
data class MealPlanDayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mealPlanId: Long,
    val date: String,               // yyyy-MM-dd
    val dayName: String,
    val weekNumber: Int,            // 1..5
    val breakfastBaseItem: String = "রুটি",
    val breakfastItemIdsJson: String = "[]",
    val breakfastLocked: Boolean = false,
    val lunchBaseItem: String = "ভাত",
    val lunchVegetableIdsJson: String = "[]",
    val lunchCurryIdsJson: String = "[]",
    val lunchBhortaIdsJson: String = "[]",
    val lunchDalIncluded: Boolean = false,
    val lunchSaladIdsJson: String = "[]",
    val lunchExtraIdsJson: String = "[]",
    val lunchLocked: Boolean = false,
    val dinnerBaseItem: String = "ভাত",
    val dinnerItemIdsJson: String = "[]",
    val dinnerLocked: Boolean = false,
    val mealType: String = "normal", // "normal" or "bhorta_day"
    val validationStatus: String = DayValidationStatus.VALID,
    val validationErrorsJson: String = "[]"
)
