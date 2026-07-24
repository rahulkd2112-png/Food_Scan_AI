package com.kdstudios.foodscanai.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import java.io.ByteArrayOutputStream
import com.google.gson.Gson
import com.kdstudios.foodscanai.database.FoodScanDatabase
import com.kdstudios.foodscanai.database.FoodScanEntity
import java.net.SocketTimeoutException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import retrofit2.HttpException

object AiAnalysisHelper {
    
    fun performAiAnalysis(
        context: Context,
        scope: CoroutineScope,
        imagebase64: String? = null,
        textPrompt: String? = null,
        manualRemoteImageUrl: String? = null,
        onLoading: (Boolean) -> Unit,
        onError: (String) -> Unit,
        onSuccess: (FoodAnalysis) -> Unit
    ) {
        scope.launch {
            onLoading(true)
            try {
                // Resize image to reduce payload size and speed up analysis
                val optimizedImageBase64 = if (imagebase64 != null) {
                    try {
                        val decodedBytes = Base64.decode(imagebase64, Base64.DEFAULT)
                        val originalBitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
                        
                        // Scale down to max 400px width/height for much faster upload and processing
                        val maxSize = 400
                        val width = originalBitmap.width
                        val height = originalBitmap.height
                        val scale = if (width > height) maxSize.toFloat() / width else maxSize.toFloat() / height
                        
                        if (scale < 1.0f) {
                            val scaledBitmap = Bitmap.createScaledBitmap(
                                originalBitmap, 
                                (width * scale).toInt(), 
                                (height * scale).toInt(), 
                                true
                            )
                            val outputStream = ByteArrayOutputStream()
                            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 50, outputStream) // Lower quality for speed
                            Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
                        } else {
                            val outputStream = ByteArrayOutputStream()
                            originalBitmap.compress(Bitmap.CompressFormat.JPEG, 50, outputStream)
                            Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
                        }
                    } catch (e: Exception) {
                        Log.e("AiAnalysisHelper", "Error optimizing image", e)
                        imagebase64.replace("\n", "").replace("\r", "") // Fallback
                    }
                } else null

                val systemPrompt = """
                    Analyze food image/text. Return JSON ONLY. NO PREAMBLE. NO SUMMARY.
                    Respond strictly with a single JSON object.
                    IMPORTANT: NEVER return the string "null" for any field. If data is missing, use empty string "" or empty list [].
                    If the image does not contain food, set productName to "Non-Food Item".

                    Accuracy Instructions:
                    1. Use the provided context (name, brand, barcode) and your own knowledge to fill missing info.
                    2. healthScore must be an integer (0-100) based on nutritional quality (Nutri-Score/WHO).
                    3. healthStatus: "Excellent" (80-100), "Intermediate" (50-79), "Worst" (0-49).

                    Format:
                    {
                      "productName": "string",
                      "brand": "string",
                      "category": "string",
                      "barcode": "string",
                      "healthScore": integer,
                      "healthStatus": "string",
                      "healthSummary": "string",
                      "starRating": float,
                      "healthImpact": "string (2 short sentences)",
                      "nutritionTips": ["string"],
                      "nutriScore": "string (A, B, C, D, or E)",
                      "novaGroup": integer (1, 2, 3, or 4),
                      "allergens": ["string"],
                      "pros": ["string"],
                      "cons": ["string"],
                      "nutrition": {"calories": "string", "protein": "string", "fat": "string", "sugar": "string", "fiber": "string", "sodium": "string"},
                      "aiAnalysis": {"whatsGood": ["string"], "whatToWatch": ["string"]},
                      "ingredients": [{"name": "string", "safety": "string"}],
                      "additives": {"count": integer, "names": ["string"]},
                      "dietCompatibility": [{"label": "string", "isCompatible": boolean}],
                      "alternatives": [{"name": "string", "score": integer, "status": "string"}],
                      "source": ["AI Vision", "Open Food Facts"]
                    }
                """.trimIndent()

                val contentParts = mutableListOf<ContentPart>()
                contentParts.add(ContentPart(type = "text", text = systemPrompt))
                
                if (textPrompt != null) {
                    contentParts.add(ContentPart(type = "text", text = "Information: $textPrompt"))
                }
                
                if (optimizedImageBase64 != null) {
                    val cleanBase64 = optimizedImageBase64.replace("\n", "").replace("\r", "")
                    contentParts.add(ContentPart(type = "image_url", image_url = ImageUrl(url = "data:image/jpeg;base64,$cleanBase64")))
                }

                val request = NvidiaRequest(
                    messages = listOf(
                        Message(role = "user", content = contentParts)
                    )
                )

                val response = NetworkModule.aiApiService.generateContent(request)
                Log.d("AiAnalysisHelper", "Full JSON Response: ${Gson().toJson(response)}")

                if (response.error != null) {
                    Log.e("AiAnalysisHelper", "API Error Body: ${response.error.message}")
                    onError("API Error: ${response.error.message}")
                    return@launch
                }

                var textResponse = response.choices?.firstOrNull()?.message?.content
                
                if (textResponse != null) {
                    Log.d("AiAnalysisHelper", "Raw Text from AI: $textResponse")
                    
                    // Extract JSON if it's embedded in text or markdown
                    textResponse = textResponse.trim()
                    val firstBrace = textResponse.indexOf('{')
                    val lastBrace = textResponse.lastIndexOf('}')
                    
                    if (firstBrace != -1 && lastBrace != -1 && lastBrace > firstBrace) {
                        textResponse = textResponse.substring(firstBrace, lastBrace + 1)
                    } else if (textResponse.startsWith("```")) {
                        // Fallback for markdown if no braces found (unlikely for valid JSON)
                        textResponse = textResponse.replace("```json", "").replace("```", "").trim()
                    }
                    
                    val analysis = try {
                        Gson().fromJson(textResponse, FoodAnalysis::class.java)
                    } catch (e: Exception) {
                        Log.e("AiAnalysisHelper", "Failed to parse JSON: $textResponse", e)
                        onError("Analysis format error. Please try again.")
                        return@launch
                    }
                    
                    // Return AI results immediately to the user
                    val initialAnalysis = analysis.copy(
                        mainImageUrl = manualRemoteImageUrl,
                        scannedDate = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date())
                    )

                    // Save to Database and get ID
                    scope.launch {
                        try {
                            val db = FoodScanDatabase.getDatabase(context)
                            val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
                            val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                            
                            val entity = FoodScanEntity(
                                productName = initialAnalysis.productName ?: "",
                                brand = initialAnalysis.brand ?: "",
                                healthScore = initialAnalysis.healthScore,
                                healthStatus = initialAnalysis.healthStatus,
                                date = dateStr,
                                time = timeStr,
                                analysisJson = Gson().toJson(initialAnalysis),
                                imageBase64 = imagebase64,
                                remoteImageUrl = manualRemoteImageUrl
                            )
                            
                            val insertedId = db.foodScanDao().insertScan(entity)
                            Log.d("AiAnalysisHelper", "Saved scan to DB with ID: $insertedId")
                            
                            // Send analysis with DB ID back to UI
                            onSuccess(initialAnalysis.copy(dbId = insertedId))

                            // Fetch images in the background and update DB
                            launch {
                                try {
                                    val api = NetworkModule.openFoodFactsApi
                                    
                                    // 1. Fetch main product image if missing
                                    var mainImageUrl: String? = manualRemoteImageUrl
                                    if (mainImageUrl == null) {
                                        val searchTerms = listOf(
                                            "${analysis.productName} ${analysis.brand}",
                                            analysis.productName ?: ""
                                        ).filter { it.isNotBlank() }

                                        for (term in searchTerms) {
                                            try {
                                                val sanitizedTerm = term.replace(Regex("[^a-zA-Z0-9 ]"), " ")
                                                val searchResult = api.searchProduct(sanitizedTerm)
                                                val products = searchResult.products
                                                
                                                if (!products.isNullOrEmpty()) {
                                                    // Best matching logic
                                                    val bestProduct = products.find { 
                                                        val pBrand = it.brands?.lowercase() ?: ""
                                                        val aBrand = analysis.brand?.lowercase() ?: ""
                                                        pBrand.contains(aBrand) || aBrand.contains(pBrand)
                                                    } ?: products.first()
                                                    
                                                    if (bestProduct.image_url != null) {
                                                        mainImageUrl = bestProduct.image_url
                                                        break
                                                    }
                                                }
                                            } catch (e: Exception) {
                                                Log.e("AiAnalysisHelper", "Error searching for: $term", e)
                                            }
                                        }
                                    }

                                    // 2. Fetch alternative images in parallel
                                    val updatedAlternatives = analysis.alternatives.map { alt ->
                                        async {
                                            try {
                                                val sanitizedAlt = alt.name.replace(Regex("[^a-zA-Z0-9 ]"), " ")
                                                val searchResult = api.searchProduct(sanitizedAlt)
                                                val products = searchResult.products
                                                
                                                if (!products.isNullOrEmpty()) {
                                                    // Simple brand match for alternatives too if possible
                                                    val bestAlt = products.find { 
                                                        it.product_name?.lowercase()?.contains(alt.name.lowercase()) == true 
                                                    } ?: products.first()
                                                    
                                                    alt.copy(imageUrl = bestAlt.image_url)
                                                } else {
                                                    alt
                                                }
                                            } catch (e: Exception) {
                                                alt
                                            }
                                        }
                                    }.awaitAll()

                                    // Update Entity with images
                                    val updatedAnalysis = initialAnalysis.copy(
                                        dbId = insertedId,
                                        mainImageUrl = mainImageUrl,
                                        alternatives = updatedAlternatives
                                    )
                                    
                                    val updatedEntity = entity.copy(
                                        id = insertedId,
                                        analysisJson = Gson().toJson(updatedAnalysis),
                                        remoteImageUrl = mainImageUrl
                                    )
                                    
                                    db.foodScanDao().updateScan(updatedEntity)
                                    Log.d("AiAnalysisHelper", "Updated scan with images in DB")
                                    
                                    // CRITICAL: Call onSuccess again to update the UI with new images
                                    onSuccess(updatedAnalysis)
                                } catch (updateError: Exception) {
                                    Log.e("AiAnalysisHelper", "Background update error", updateError)
                                }
                            }
                        } catch (saveError: Exception) {
                            Log.e("AiAnalysisHelper", "Initial save error", saveError)
                            onSuccess(initialAnalysis)
                        }
                    }
                } else {
                    onError("No AI response received")
                }
            } catch (e: HttpException) {
                val errorMsg = when (e.code()) {
                    401 -> "Unauthorized: Check App Key"
                    429 -> "Too Many Requests: Please wait"
                    else -> "AI Error: ${e.code()}"
                }
                Log.e("AiAnalysisHelper", "HTTP Error $errorMsg", e)
                
                // Fallback for HTTP errors
                if (textPrompt != null) {
                    try {
                        val api = NetworkModule.openFoodFactsApi
                        val productName = textPrompt.substringAfter("Product: ").substringBefore(",")
                        val searchResult = api.searchProduct(productName)
                        val product = searchResult.products?.firstOrNull()
                        
                        if (product != null) {
                            val score = product.nutriscore_score ?: 0
                            val status = when {
                                score >= 80 -> "Excellent"
                                score >= 50 -> "Intermediate"
                                else -> "Worst"
                            }
                            val fallbackAnalysis = FoodAnalysis(
                                productName = product.product_name ?: productName,
                                brand = product.brands ?: "Unknown",
                                category = product.categories?.split(",")?.firstOrNull(),
                                healthScore = score,
                                healthStatus = status,
                                healthSummary = "AI limit reached. Showing basic info from database.",
                                starRating = 0f,
                                nutriScore = product.nutriscore_grade?.uppercase(),
                                novaGroup = product.nova_group,
                                source = listOf("Open Food Facts"),
                                nutrition = NutritionSummary(
                                    calories = "${product.nutriments?.energy_100g ?: 0} kcal",
                                    protein = "${product.nutriments?.proteins_100g ?: 0} g",
                                    fat = "${product.nutriments?.fat_100g ?: 0} g",
                                    sugar = "${product.nutriments?.sugar_100g ?: 0} g",
                                    fiber = "${product.nutriments?.fiber_100g ?: 0} g",
                                    sodium = "${product.nutriments?.sodium_100g ?: 0} mg"
                                ),
                                aiAnalysis = AiAnalysisDetails(whatsGood = emptyList(), whatToWatch = emptyList()),
                                ingredients = emptyList(),
                                dietCompatibility = emptyList(),
                                alternatives = emptyList(),
                                mainImageUrl = product.image_url ?: manualRemoteImageUrl,
                                scannedDate = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date())
                            )
                            onSuccess(fallbackAnalysis)
                            return@launch
                        }
                    } catch (fallbackError: Exception) {
                        Log.e("AiAnalysisHelper", "Fallback failed after HTTP error", fallbackError)
                    }
                }
                
                onError(errorMsg)
            } catch (e: SocketTimeoutException) {
                Log.e("AiAnalysisHelper", "Timeout during scan", e)
                onError("Analysis timed out. Please try again with a clearer image.")
            } catch (e: Exception) {
                Log.e("AiAnalysisHelper", "Error during scan", e)
                
                // INTELLIGENT FALLBACK
                if (textPrompt != null) {
                    try {
                        val api = NetworkModule.openFoodFactsApi
                        val productName = textPrompt.substringAfter("Product: ").substringBefore(",")
                        val searchResult = api.searchProduct(productName)
                        val product = searchResult.products?.firstOrNull()
                        
                        if (product != null) {
                            val score = product.nutriscore_score ?: 0
                            val status = when {
                                score >= 80 -> "Excellent"
                                score >= 50 -> "Intermediate"
                                else -> "Worst"
                            }
                            val fallbackAnalysis = FoodAnalysis(
                                productName = product.product_name ?: productName,
                                brand = product.brands ?: "Unknown",
                                category = product.categories?.split(",")?.firstOrNull(),
                                healthScore = score,
                                healthStatus = status,
                                healthSummary = "AI analysis skipped. Showing basic info from database.",
                                starRating = 0f,
                                nutriScore = product.nutriscore_grade?.uppercase(),
                                novaGroup = product.nova_group,
                                source = listOf("Open Food Facts"),
                                nutrition = NutritionSummary(
                                    calories = "${product.nutriments?.energy_100g ?: 0} kcal",
                                    protein = "${product.nutriments?.proteins_100g ?: 0} g",
                                    fat = "${product.nutriments?.fat_100g ?: 0} g",
                                    sugar = "${product.nutriments?.sugar_100g ?: 0} g",
                                    fiber = "${product.nutriments?.fiber_100g ?: 0} g",
                                    sodium = "${product.nutriments?.sodium_100g ?: 0} mg"
                                ),
                                aiAnalysis = AiAnalysisDetails(whatsGood = emptyList(), whatToWatch = emptyList()),
                                ingredients = emptyList(),
                                dietCompatibility = emptyList(),
                                alternatives = emptyList(),
                                mainImageUrl = product.image_url ?: manualRemoteImageUrl,
                                scannedDate = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date())
                            )
                            onSuccess(fallbackAnalysis)
                            return@launch
                        }
                    } catch (fallbackError: Exception) {
                        Log.e("AiAnalysisHelper", "Fallback also failed", fallbackError)
                    }
                }

                onError("Error: ${e.localizedMessage}")
            } finally {
                onLoading(false)
            }
        }
    }
}
