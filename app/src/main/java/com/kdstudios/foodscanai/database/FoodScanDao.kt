package com.kdstudios.foodscanai.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodScanDao {
    @Query("SELECT * FROM food_scans ORDER BY id DESC")
    fun getAllScans(): Flow<List<FoodScanEntity>>

    @Query("SELECT * FROM food_scans WHERE isFavorite = 1 ORDER BY id DESC")
    fun getFavoriteScans(): Flow<List<FoodScanEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScan(scan: FoodScanEntity): Long

    @Update
    suspend fun updateScan(scan: FoodScanEntity)

    @Delete
    suspend fun deleteScan(scan: FoodScanEntity)

    @Query("DELETE FROM food_scans WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE food_scans SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavoriteStatus(id: Long, isFavorite: Boolean)
}
