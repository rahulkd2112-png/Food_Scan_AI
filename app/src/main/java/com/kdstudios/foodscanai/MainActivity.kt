package com.kdstudios.foodscanai

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.kdstudios.foodscanai.database.FoodScanDatabase
import com.kdstudios.foodscanai.ui.components.AppBackground
import com.kdstudios.foodscanai.ui.theme.FoodScanAITheme
import com.kdstudios.foodscanai.worker.DailyHealthNewsWorker
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AdManager.initialize(this)
        enableEdgeToEdge()
        
        scheduleDailyNewsWorker()
        
        setContent {
            FoodScanAITheme {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                var showSplash by remember { mutableStateOf(true) }
                
                // Request Notification Permission for Android 13+
                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { isGranted ->
                    // Handle permission result if needed
                }

                LaunchedEffect(Unit) {
                    // Insert a test news item to verify UI/DB connection
                    scope.launch {
                        val db = FoodScanDatabase.getDatabase(context)
                        val count = db.newsDao().newsExists("Welcome to FoodScan AI Health News")
                        if (count == 0) {
                            db.newsDao().insertNews(listOf(
                                com.kdstudios.foodscanai.database.NewsEntity(
                                    title = "Welcome to FoodScan AI Health News",
                                    description = "You will receive daily health updates and safety alerts here.",
                                    content = "Our AI system will fetch the most relevant health news for you every day. Stay tuned for medical breakthroughs, nutrition tips, and food safety alerts.",
                                    date = "Just now",
                                    url = ""
                                )
                            ))
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        if (ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                if (showSplash) {
                    SplashScreen(onAnimationFinished = {
                        showSplash = false
                    })
                } else {
                    HomeScreen()
                }
            }
        }
    }

    private fun scheduleDailyNewsWorker() {
        val workManager = WorkManager.getInstance(applicationContext)

        // Periodic work for daily updates
        val periodicWorkRequest = PeriodicWorkRequestBuilder<DailyHealthNewsWorker>(
            24, TimeUnit.HOURS
        )
            .setInitialDelay(24, TimeUnit.HOURS) // Start periodic after 24h
            .addTag("daily_news_periodic")
            .build()

        workManager.enqueueUniquePeriodicWork(
            "DailyHealthNewsPeriodic",
            ExistingPeriodicWorkPolicy.KEEP,
            periodicWorkRequest
        )

        // One-time work to fetch news immediately on first launch
        val oneTimeWorkRequest = androidx.work.OneTimeWorkRequestBuilder<DailyHealthNewsWorker>()
            .addTag("daily_news_one_time")
            .build()

        workManager.enqueueUniqueWork(
            "DailyHealthNewsOneTime",
            androidx.work.ExistingWorkPolicy.REPLACE, // Change to REPLACE to ensure it runs now
            oneTimeWorkRequest
        )
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    FoodScanAITheme {
        Greeting("Android")
    }
}