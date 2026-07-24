package com.kdstudios.foodscanai.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface NewsDao {
    @Query("SELECT * FROM health_news ORDER BY timestamp DESC")
    fun getAllNews(): Flow<List<NewsEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNews(news: List<NewsEntity>)

    @Query("DELETE FROM health_news WHERE timestamp < :threshold")
    suspend fun deleteOldNews(threshold: Long)

    @Update
    suspend fun updateNews(news: NewsEntity)

    @Query("SELECT COUNT(*) FROM health_news WHERE title = :title")
    suspend fun newsExists(title: String): Int
}
