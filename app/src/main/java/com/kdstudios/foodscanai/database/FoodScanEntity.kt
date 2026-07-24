package com.kdstudios.foodscanai.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.kdstudios.foodscanai.network.FoodAnalysis

@Entity(tableName = "food_scans")
data class FoodScanEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val productName: String,
    val brand: String,
    val healthScore: Int,
    val healthStatus: String,
    val date: String,
    val time: String,
    val isFavorite: Boolean = false,
    val analysisJson: String, // Store the full FoodAnalysis as JSON
    val imageBase64: String? = null,
    val remoteImageUrl: String? = null
)
