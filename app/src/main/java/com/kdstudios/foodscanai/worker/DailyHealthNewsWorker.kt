package com.kdstudios.foodscanai.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.kdstudios.foodscanai.MainActivity
import com.kdstudios.foodscanai.R
import com.kdstudios.foodscanai.database.FoodScanDatabase
import com.kdstudios.foodscanai.database.NewsEntity
import com.kdstudios.foodscanai.network.NetworkModule
import java.text.SimpleDateFormat
import java.util.*

class DailyHealthNewsWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        Log.d("DailyNewsWorker", "Starting daily news fetch...")
        
        try {
            var response = try {
                NetworkModule.newsApiService.getHealthNews(country = "us")
            } catch (e: Exception) {
                Log.e("DailyNewsWorker", "Top headlines US failed, trying global search", e)
                if (e is retrofit2.HttpException) {
                    val errorBody = e.response()?.errorBody()?.string()
                    Log.e("DailyNewsWorker", "HTTP Error details: $errorBody")
                }
                NetworkModule.newsApiService.searchHealthNews()
            }

            Log.d("DailyNewsWorker", "Response status: ${response.status}, count: ${response.totalResults}")
            
            // If top-headlines was empty, try search
            if (response.status == "ok" && response.articles.isEmpty()) {
                Log.d("DailyNewsWorker", "Top headlines empty, trying everything search...")
                response = NetworkModule.newsApiService.searchHealthNews()
            }

            if (response.status == "ok" && response.articles.isNotEmpty()) {
                val db = FoodScanDatabase.getDatabase(applicationContext)
                val newsDao = db.newsDao()
                
                val newsEntities = response.articles.filter { it.title != null }.map { article ->
                    NewsEntity(
                        title = article.title!!,
                        description = article.description ?: "",
                        content = article.content ?: article.description ?: "",
                        date = article.publishedAt ?: SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()),
                        url = article.url ?: "",
                        imageUrl = article.urlToImage
                    )
                }
                
                // Save to DB
                newsDao.insertNews(newsEntities)
                
                // Show notification for the top news
                showNotification(newsEntities.first().title, newsEntities.first().description)
                
                // Cleanup old news (older than 7 days)
                val sevenDaysAgo = System.currentTimeMillis() - (7 * 24 * 60 * 60 * 1000)
                newsDao.deleteOldNews(sevenDaysAgo)
                
                return Result.success()
            }
        } catch (e: Exception) {
            Log.e("DailyNewsWorker", "Error fetching news", e)
            if (e is retrofit2.HttpException) {
                val errorBody = e.response()?.errorBody()?.string()
                Log.e("DailyNewsWorker", "Critical HTTP Error: ${e.code()} - $errorBody")
            }
            return Result.retry()
        }
        
        return Result.success()
    }

    private fun showNotification(title: String, description: String) {
        val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "health_news_channel"
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Daily Health News",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                this.description = "Daily health tips and safety alerts"
            }
            notificationManager.createNotificationChannel(channel)
        }
        
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("OPEN_NOTIFICATIONS", true)
        }
        
        val pendingIntent = PendingIntent.getActivity(
            applicationContext, 
            0, 
            intent, 
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground) // Use default icon
            .setContentTitle(title)
            .setContentText(description)
            .setStyle(NotificationCompat.BigTextStyle().bigText(description))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
            
        notificationManager.notify(1001, notification)
    }
}
