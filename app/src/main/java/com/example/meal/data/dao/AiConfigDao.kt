package com.example.meal.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.meal.data.model.AiConfigurationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AiConfigDao {

    @Query("SELECT * FROM ai_configuration WHERE id = 1 LIMIT 1")
    fun getConfig(): Flow<AiConfigurationEntity?>

    @Query("SELECT * FROM ai_configuration WHERE id = 1 LIMIT 1")
    suspend fun getConfigSync(): AiConfigurationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: AiConfigurationEntity)
}
