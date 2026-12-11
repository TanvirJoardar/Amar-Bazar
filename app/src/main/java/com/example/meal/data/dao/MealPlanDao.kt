package com.example.meal.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.meal.data.model.MealPlanDayEntity
import com.example.meal.data.model.MealPlanEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MealPlanDao {

    @Query("SELECT * FROM meal_plans ORDER BY year DESC, month DESC")
    fun getAllMealPlans(): Flow<List<MealPlanEntity>>

    @Query("SELECT * FROM meal_plans ORDER BY year DESC, month DESC")
    suspend fun getAllMealPlansSync(): List<MealPlanEntity>

    @Query("SELECT * FROM meal_plans WHERE month = :month AND year = :year LIMIT 1")
    fun getMealPlanForMonth(month: Int, year: Int): Flow<MealPlanEntity?>

    @Query("SELECT * FROM meal_plans WHERE month = :month AND year = :year LIMIT 1")
    suspend fun getMealPlanForMonthSync(month: Int, year: Int): MealPlanEntity?

    @Query("SELECT * FROM meal_plans WHERE id = :id LIMIT 1")
    suspend fun getMealPlanById(id: Long): MealPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMealPlan(plan: MealPlanEntity): Long

    @Update
    suspend fun updateMealPlan(plan: MealPlanEntity)

    @Delete
    suspend fun deleteMealPlan(plan: MealPlanEntity)

    @Query("DELETE FROM meal_plans WHERE month = :month AND year = :year")
    suspend fun deleteMealPlanForMonth(month: Int, year: Int)

    // Days
    @Query("SELECT * FROM meal_plan_days WHERE mealPlanId = :mealPlanId ORDER BY date ASC")
    fun getDaysForPlan(mealPlanId: Long): Flow<List<MealPlanDayEntity>>

    @Query("SELECT * FROM meal_plan_days WHERE mealPlanId = :mealPlanId ORDER BY date ASC")
    suspend fun getDaysForPlanSync(mealPlanId: Long): List<MealPlanDayEntity>

    @Query("SELECT * FROM meal_plan_days WHERE mealPlanId = :mealPlanId ORDER BY date DESC LIMIT 1")
    suspend fun getLastDayOfPlanSync(mealPlanId: Long): MealPlanDayEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDays(days: List<MealPlanDayEntity>)

    @Update
    suspend fun updateDay(day: MealPlanDayEntity)

    @Query("DELETE FROM meal_plan_days WHERE mealPlanId = :mealPlanId")
    suspend fun deleteDaysForPlan(mealPlanId: Long)

    @Query("DELETE FROM meal_plan_days WHERE mealPlanId = :mealPlanId AND weekNumber = :weekNumber")
    suspend fun deleteDaysForWeek(mealPlanId: Long, weekNumber: Int)
}
