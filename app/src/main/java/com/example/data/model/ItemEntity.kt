package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "items",
    indices = [Index("monthKey"), Index("categoryId")]
)
data class ItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val monthKey: String,
    val categoryId: Long,
    val name: String,
    val buyQty: Double,
    val buyUnit: String,        // list tab
    val rate: Double,
    val refQty: Double,
    val refUnit: String,        // unit tab
    val estimated: Double,      // derived, stored for fast queries
    val actualPrice: Double?,   // null = use estimated
    val done: Boolean,
    val disabled: Boolean,
    val sortOrder: Int
)
