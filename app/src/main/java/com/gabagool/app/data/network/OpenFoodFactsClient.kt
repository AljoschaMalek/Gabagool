package com.gabagool.app.data.network

import com.gabagool.app.BuildConfig
import com.gabagool.app.data.db.FoodItemEntity
import com.gabagool.app.domain.UnitConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

sealed interface BarcodeLookupResult {
    data class Found(val food: FoodItemEntity, val fromLocalDb: Boolean) : BarcodeLookupResult
    data object NotFound : BarcodeLookupResult
    data class Error(val message: String) : BarcodeLookupResult
}

/**
 * Lightweight Open Food Facts v2 client (great coverage of German supermarkets:
 * REWE, Edeka, Lidl, Aldi, dm, etc.). Matched items are cached locally into Room.
 */
class OpenFoodFactsClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchProduct(barcode: String): BarcodeLookupResult = withContext(Dispatchers.IO) {
        val cleaned = barcode.trim().filter { it.isDigit() }
        if (cleaned.length < 6) return@withContext BarcodeLookupResult.NotFound

        val url = "https://world.openfoodfacts.org/api/v2/product/$cleaned.json" +
            "?fields=product_name,product_name_de,product_name_en,brands,nutriments,serving_quantity,serving_size"

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "GabagoolAndroid/${BuildConfig.VERSION_NAME} (https://github.com/AljoschaMalek/Gabagool)")
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                // Open Food Facts answers 404 for barcodes it doesn't know. That's a miss, not a failure.
                if (response.code == 404) return@withContext BarcodeLookupResult.NotFound
                if (!response.isSuccessful) {
                    return@withContext BarcodeLookupResult.Error("HTTP ${response.code}")
                }
                val body = response.body?.string() ?: return@withContext BarcodeLookupResult.NotFound
                parseOffResponse(cleaned, body)
            }
        }.getOrElse { ex ->
            BarcodeLookupResult.Error(ex.message ?: "Network error")
        }
    }

    internal fun parseOffResponse(barcode: String, rawJson: String): BarcodeLookupResult {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val status = root["status"]?.jsonPrimitive?.intOrNull ?: 0
        if (status != 1) return BarcodeLookupResult.NotFound

        val product = root["product"]?.jsonObject ?: return BarcodeLookupResult.NotFound
        val nameDe = product.stringOrNull("product_name_de")
            ?: product.stringOrNull("product_name")
        // Prefer the German/native pack name over product_name_en, which is often missing or vandalized on DE barcodes.
        val primaryName = product.stringOrNull("product_name_de")
            ?: product.stringOrNull("product_name")
            ?: product.stringOrNull("product_name_en")
            ?: "Scanned Product ($barcode)"
        val brand = product.stringOrNull("brands")?.split(",")?.firstOrNull()?.trim()

        val nutriments = product["nutriments"]?.jsonObject ?: JsonObject(emptyMap())
        val kcal = nutriments.doubleOrNull("energy-kcal_100g")
            ?: nutriments.doubleOrNull("energy-kj_100g")?.div(UnitConverter.KJ_PER_KCAL)
            // Older entries only carry the plain "energy" field, which is always in kJ.
            ?: nutriments.doubleOrNull("energy_100g")?.div(UnitConverter.KJ_PER_KCAL)
            ?: 0.0
        val protein = nutriments.doubleOrNull("proteins_100g") ?: 0.0
        val carbs = nutriments.doubleOrNull("carbohydrates_100g") ?: 0.0
        val fat = nutriments.doubleOrNull("fat_100g") ?: 0.0
        val fiber = nutriments.doubleOrNull("fiber_100g") ?: 0.0

        val servingQty = product["serving_quantity"]?.jsonPrimitive?.doubleOrNull
        val servingLabel = product.stringOrNull("serving_size")?.take(24)

        val food = FoodItemEntity(
            nameEn = primaryName.trim(),
            nameDe = nameDe?.trim(),
            brand = brand?.takeIf { it.isNotBlank() },
            barcode = barcode,
            kcalPer100g = kcal,
            proteinPer100g = protein,
            carbsPer100g = carbs,
            fatPer100g = fat,
            fiberPer100g = fiber,
            defaultPortionLabel = if (servingQty != null && servingQty > 0) (servingLabel ?: "serving") else null,
            defaultPortionGrams = servingQty?.takeIf { it > 0.0 },
            source = "OPEN_FOOD_FACTS"
        )
        return BarcodeLookupResult.Found(food = food, fromLocalDb = false)
    }

    private fun JsonObject.stringOrNull(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

    private fun JsonObject.doubleOrNull(key: String): Double? =
        this[key]?.jsonPrimitive?.doubleOrNull
            ?: this[key]?.jsonPrimitive?.contentOrNull?.replace(',', '.')?.toDoubleOrNull()
}
