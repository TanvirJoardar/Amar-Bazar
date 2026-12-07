package com.example.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.ExtraExpenseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExtraExpenseDao {
    @Query("SELECT * FROM extra_expenses WHERE monthKey = :monthKey ORDER BY date DESC, id DESC")
    fun getExtrasForMonth(monthKey: String): Flow<List<ExtraExpenseEntity>>

    @Query("SELECT * FROM extra_expenses WHERE monthKey = :monthKey ORDER BY date DESC, id DESC")
    suspend fun getExtrasForMonthSync(monthKey: String): List<ExtraExpenseEntity>

    @Query("SELECT * FROM extra_expenses ORDER BY date DESC, id DESC")
    suspend fun getAllExtrasSync(): List<ExtraExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExtra(extra: ExtraExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExtras(extras: List<ExtraExpenseEntity>)

    @Delete
    suspend fun deleteExtra(extra: ExtraExpenseEntity)

    @Query("DELETE FROM extra_expenses WHERE monthKey = :monthKey")
    suspend fun deleteExtrasForMonth(monthKey: String)

    @Query("DELETE FROM extra_expenses")
    suspend fun deleteAllExtras()
}
