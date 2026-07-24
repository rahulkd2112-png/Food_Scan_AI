package com.kdstudios.foodscanai.network

import com.google.gson.annotations.SerializedName
import retrofit2.http.Body
import retrofit2.http.POST

interface AiApiService {
    @POST("/")
    suspend fun generateContent(@Body request: NvidiaRequest): NvidiaResponse
}

// OpenAI / NVIDIA Style Request Models
data class NvidiaRequest(
    val model: String = "meta/llama-3.2-11b-vision-instruct",
    val messages: List<Message>,
    val max_tokens: Int = 1024,
    val temperature: Double = 0.2,
    val top_p: Double = 0.7,
    val stream: Boolean = false
)

data class Message(
    val role: String,
    val content: List<ContentPart>
)

data class ContentPart(
    val type: String,
    val text: String? = null,
    val image_url: ImageUrl? = null
)

data class ImageUrl(
    val url: String // data:image/jpeg;base64,{base64_data}
)

// Response Models
data class NvidiaResponse(
    val choices: List<Choice>? = null,
    val usage: Usage? = null,
    val error: NvidiaError? = null
)

data class Choice(
    val message: ResponseMessage? = null,
    val finish_reason: String? = null
)

data class ResponseMessage(
    val content: String? = null
)

data class Usage(
    val prompt_tokens: Int,
    val completion_tokens: Int,
    val total_tokens: Int
)

data class NvidiaError(
    val message: String,
    val type: String?,
    val code: String?
)

// Models for structured food analysis returned by AI in JSON format
data class FoodAnalysis(
    @SerializedName("productName") val productName: String? = null,
    @SerializedName("brand") val brand: String? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("barcode") val barcode: String? = null,
    @SerializedName("healthScore") val healthScore: Int,
    @SerializedName("healthStatus") val healthStatus: String,
    @SerializedName("healthSummary") val healthSummary: String,
    @SerializedName("starRating") val starRating: Float,
    @SerializedName("nutrition") val nutrition: NutritionSummary,
    @SerializedName("aiAnalysis") val aiAnalysis: AiAnalysisDetails,
    @SerializedName("ingredients") val ingredients: List<IngredientItem>,
    @SerializedName("additives") val additives: AdditiveDetails? = null,
    @SerializedName("dietCompatibility") val dietCompatibility: List<DietBadgeInfo>,
    @SerializedName("alternatives") val alternatives: List<AlternativeProduct>,
    @SerializedName("healthImpact") val healthImpact: String? = null,
    @SerializedName("nutritionTips") val nutritionTips: List<String>? = null,
    @SerializedName("mainImageUrl") val mainImageUrl: String? = null,
    @SerializedName("dbId") val dbId: Long? = null,
    @SerializedName("scannedDate") val scannedDate: String? = null,
    
    // New Enhanced Fields
    @SerializedName("nutriScore") val nutriScore: String? = null,
    @SerializedName("novaGroup") val novaGroup: Int? = null,
    @SerializedName("allergens") val allergens: List<String>? = null,
    @SerializedName("pros") val pros: List<String>? = null,
    @SerializedName("cons") val cons: List<String>? = null,
    @SerializedName("source") val source: List<String>? = listOf("AI Vision")
)

data class NutritionSummary(
    @SerializedName("calories") val calories: String,
    @SerializedName("protein") val protein: String,
    @SerializedName("fat") val fat: String,
    @SerializedName("sugar") val sugar: String,
    @SerializedName("fiber") val fiber: String,
    @SerializedName("sodium") val sodium: String
)

data class AiAnalysisDetails(
    @SerializedName("whatsGood") val whatsGood: List<String>,
    @SerializedName("whatToWatch") val whatToWatch: List<String>
)

data class IngredientItem(
    @SerializedName("name") val name: String,
    @SerializedName("safety") val safety: String
)

data class AdditiveDetails(
    @SerializedName("count") val count: Int,
    @SerializedName("names") val names: List<String>
)

data class DietBadgeInfo(
    @SerializedName("label") val label: String,
    @SerializedName("isCompatible") val isCompatible: Boolean
)

data class AlternativeProduct(
    @SerializedName("name") val name: String,
    @SerializedName("score") val score: Int,
    @SerializedName("status") val status: String,
    @SerializedName("imageUrl") val imageUrl: String? = null
)
