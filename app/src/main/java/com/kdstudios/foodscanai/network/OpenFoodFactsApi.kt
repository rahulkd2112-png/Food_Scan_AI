package com.kdstudios.foodscanai.network

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface OpenFoodFactsApi {
    @GET("api/v2/product/{barcode}.json")
    suspend fun getProduct(@Path("barcode") barcode: String): ProductResponse

    @GET("cgi/search.pl?json=1&page_size=10")
    suspend fun searchProduct(@Query("search_terms") query: String): SearchResponse
}

data class ProductResponse(
    val status: Int,
    val product: Product?
)

data class SearchResponse(
    val count: Int,
    val products: List<Product>?
)

data class Product(
    val _id: String?,
    val product_name: String?,
    val image_url: String?,
    val brands: String?,
    val quantity: String?,
    val nutriments: Nutriments?,
    val nutriscore_score: Int?,
    val nutriscore_grade: String?,
    val nova_group: Int?,
    val additives_tags: List<String>?,
    val ingredients_text: String?,
    val categories: String?
)

data class Nutriments(
    val energy_100g: Double?,
    val proteins_100g: Double?,
    val fat_100g: Double?,
    val carbohydrates_100g: Double?,
    val sugar_100g: Double?,
    val fiber_100g: Double?,
    val sodium_100g: Double?,
    val salt_100g: Double?
)
