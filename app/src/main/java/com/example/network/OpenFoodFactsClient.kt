package com.example.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class OpenFoodFactsResponse(
    val status: Int = 0,
    val product: OpenFoodFactsProduct? = null
)

@JsonClass(generateAdapter = true)
data class OpenFoodFactsProduct(
    @param:Json(name = "product_name_it") val productNameIt: String? = null,
    @param:Json(name = "product_name") val productName: String? = null,
    val brands: String? = null,
    val quantity: String? = null,
    @param:Json(name = "categories_tags") val categoriesTags: List<String> = emptyList()
)

interface OpenFoodFactsApi {
    @GET("api/v2/product/{barcode}.json")
    suspend fun getProduct(@Path("barcode") barcode: String): OpenFoodFactsResponse
}

data class ScannedProductLookup(
    val barcode: String,
    val displayName: String,
    val brand: String,
    val quantityText: String,
    val categoryHint: String
)

object OpenFoodFactsClient {
    private val moshi = Moshi.Builder().build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val api: OpenFoodFactsApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://world.openfoodfacts.org/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenFoodFactsApi::class.java)
    }

    suspend fun lookupBarcode(barcode: String): ScannedProductLookup? {
        val clean = barcode.trim()
        if (clean.isBlank()) return null
        return try {
            val response = api.getProduct(clean)
            if (response.status != 1 || response.product == null) return null
            val product = response.product
            val rawName = product.productNameIt?.takeIf { it.isNotBlank() }
                ?: product.productName?.takeIf { it.isNotBlank() }
                ?: return null
            val brand = product.brands?.split(",")?.firstOrNull()?.trim().orEmpty()
            val qty = product.quantity?.trim().orEmpty()
            val fullName = buildString {
                append(rawName.trim())
                if (brand.isNotBlank() && !rawName.contains(brand, ignoreCase = true)) {
                    append(" ")
                    append(brand)
                }
                if (qty.isNotBlank() && !rawName.contains(qty, ignoreCase = true)) {
                    append(" (")
                    append(qty)
                    append(")")
                }
            }
            val tagsText = product.categoriesTags.joinToString(" ")
            ScannedProductLookup(
                barcode = clean,
                displayName = fullName.take(110),
                brand = brand,
                quantityText = qty,
                categoryHint = tagsText
            )
        } catch (_: Exception) {
            null
        }
    }
}
