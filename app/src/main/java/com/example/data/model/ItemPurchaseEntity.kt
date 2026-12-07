package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "item_purchases",
    indices = [Index("itemId"), Index("monthKey")]
)
data class ItemPurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long,
    val monthKey: String,
    val qty: Double,
    val price: Double,
    val date: String, // "yyyy-MM-dd"
    val note: String = ""
)
