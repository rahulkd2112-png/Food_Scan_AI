package com.kdstudios.foodscanai.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "health_news")
data class NewsEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val description: String,
    val content: String,
    val date: String,
    val url: String,
    val imageUrl: String? = null,
    val isRead: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
