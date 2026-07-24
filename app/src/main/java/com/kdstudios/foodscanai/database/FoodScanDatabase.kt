package com.kdstudios.foodscanai.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [FoodScanEntity::class, NewsEntity::class], version = 2, exportSchema = false)
abstract class FoodScanDatabase : RoomDatabase() {
    abstract fun foodScanDao(): FoodScanDao
    abstract fun newsDao(): NewsDao

    companion object {
        @Volatile
        private var INSTANCE: FoodScanDatabase? = null

        fun getDatabase(context: Context): FoodScanDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    FoodScanDatabase::class.java,
                    "food_scan_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
