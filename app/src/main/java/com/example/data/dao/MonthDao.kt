package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.MonthEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MonthDao {
    @Query("SELECT * FROM months WHERE `key` = :key")
    fun getMonth(key: String): Flow<MonthEntity?>

    @Query("SELECT * FROM months WHERE `key` = :key")
    suspend fun getMonthSync(key: String): MonthEntity?

    @Query("SELECT * FROM months ORDER BY `key` DESC")
    fun getAllMonths(): Flow<List<MonthEntity>>

    @Query("SELECT * FROM months ORDER BY `key` DESC")
    suspend fun getAllMonthsSync(): List<MonthEntity>

    @Query("SELECT * FROM months WHERE `key` < :beforeKey ORDER BY `key` DESC LIMIT 1")
    suspend fun getNearestEarlierMonth(beforeKey: String): MonthEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMonth(month: MonthEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMonths(months: List<MonthEntity>)

    @Update
    suspend fun updateMonth(month: MonthEntity)

    @Query("DELETE FROM months")
    suspend fun deleteAllMonths()
}
