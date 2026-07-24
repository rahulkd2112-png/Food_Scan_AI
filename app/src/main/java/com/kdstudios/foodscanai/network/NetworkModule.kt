package com.kdstudios.foodscanai.network

import android.util.Log
import com.kdstudios.foodscanai.BuildConfig
import java.util.concurrent.TimeUnit
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object NetworkModule {
    private const val TAG = "NetworkModule"
    private const val AI_BASE_URL = "https://foodscan-api.rahulkd2112.workers.dev/"
    private const val OFF_BASE_URL = "https://world.openfoodfacts.org/"
    private const val NEWS_BASE_URL = "https://newsapi.org/v2/"

    private val loggingInterceptor = HttpLoggingInterceptor { message ->
        Log.d(TAG, message)
    }.apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val headerInterceptor = Interceptor { chain ->
        val request = chain.request().newBuilder()
            .addHeader("x-app-key", BuildConfig.AI_APP_KEY)
            .build()
        
        Log.d(TAG, "Outgoing AI Request: ${request.url}")
        
        val response = chain.proceed(request)
        
        if (!response.isSuccessful) {
            Log.e(TAG, "AI Request Failed: ${response.code} ${response.message}")
            when (response.code) {
                401 -> Log.e(TAG, "401 Unauthorized: Invalid or missing x-app-key")
                429 -> Log.e(TAG, "429 Too Many Requests: Worker rate limit hit")
            }
        }
        
        response
    }

    // Required by OpenFoodFacts to identify the app and avoid 503 errors
    private val offHeaderInterceptor = Interceptor { chain ->
        val request = chain.request().newBuilder()
            .header("User-Agent", "FoodScanAI - Android - Version 1.0 - rahulkd2112@gmail.com")
            .build()
        chain.proceed(request)
    }

    private val newsHeaderInterceptor = Interceptor { chain ->
        val request = chain.request().newBuilder()
            .header("X-Api-Key", BuildConfig.NEWS_API_KEY)
            .header("User-Agent", "FoodScanAI-Android/1.0")
            .build()
        chain.proceed(request)
    }

    // Simple retry interceptor for 503/504 errors
    private val retryInterceptor = Interceptor { chain ->
        var response = chain.proceed(chain.request())
        var tryCount = 0
        val maxLimit = 2

        while (!response.isSuccessful && (response.code == 503 || response.code == 504) && tryCount < maxLimit) {
            Log.d(TAG, "Retrying request... (${tryCount + 1})")
            tryCount++
            response.close()
            Thread.sleep(1000) // Wait 1s before retry
            response = chain.proceed(chain.request())
        }
        response
    }

    private val aiOkHttpClient = OkHttpClient.Builder()
        .connectTimeout(120, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .addInterceptor(headerInterceptor)
        .addInterceptor(loggingInterceptor)
        .build()

    private val offOkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addInterceptor(offHeaderInterceptor)
        .addInterceptor(retryInterceptor)
        .addInterceptor(loggingInterceptor)
        .build()

    private val newsOkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addInterceptor(newsHeaderInterceptor)
        .addInterceptor(loggingInterceptor)
        .build()

    val aiApiService: AiApiService by lazy {
        Retrofit.Builder()
            .baseUrl(AI_BASE_URL)
            .client(aiOkHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AiApiService::class.java)
    }

    val openFoodFactsApi: OpenFoodFactsApi by lazy {
        Retrofit.Builder()
            .baseUrl(OFF_BASE_URL)
            .client(offOkHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OpenFoodFactsApi::class.java)
    }

    val newsApiService: NewsApiService by lazy {
        Retrofit.Builder()
            .baseUrl(NEWS_BASE_URL)
            .client(newsOkHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(NewsApiService::class.java)
    }
}
