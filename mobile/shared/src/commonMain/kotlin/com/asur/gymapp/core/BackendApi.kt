package com.asur.gymapp.core

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.url
import kotlin.coroutines.cancellation.CancellationException
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

const val BACKEND_BASE_URL = "https://lift-log-9yxs.onrender.com"

/**
 * The food proxy on Render. Its free plan sleeps when idle and takes up to a
 * minute to wake, so the request timeout is generous; a dead connection still
 * fails within 15 seconds. expectSuccess turns an error status into an
 * exception instead of trying to read the error body as food.
 */
private val httpClient = HttpClient {
    expectSuccess = true
    install(HttpTimeout) {
        connectTimeoutMillis = 15_000
        requestTimeoutMillis = 70_000
    }
}

private suspend fun foodRequest(block: suspend () -> String): String =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw FoodServiceException(foodServiceMessage(e), e)
    }
private val json = Json { ignoreUnknownKeys = true }

suspend fun searchFood(query: String): List<FoodSearchResult> {
    val localResults = supabase.postgrest.rpc(
        "search_local_foods",
        buildJsonObject { put("p_query", query) }
    ).decodeList<LocalFoodRow>()

    if (localResults.isNotEmpty()) {
        return localResults.map {
            FoodSearchResult(
                fdcId = it.fdc_id,
                description = it.description,
                dataType = it.data_type,
                brandOwner = it.brand_owner,
                caloriesPer100g = it.calories_per_100g,
                proteinPer100g = it.protein_per_100g,
                fatPer100g = it.fat_per_100g,
                fiberPer100g = it.fiber_per_100g
            )
        }
    }

    val response = foodRequest {
        httpClient.get {
            url("$BACKEND_BASE_URL/food/search")
            parameter("q", query)
        }.body()
    }
    return json.decodeFromString(response)
}

suspend fun getFoodPortions(fdcId: Long): FoodDetail {
    val localRow = supabase.postgrest.from("local_foods")
        .select { filter { eq("fdc_id", fdcId) } }
        .decodeSingleOrNull<LocalFoodRow>()

    if (localRow != null) {
        val portions = supabase.postgrest.rpc(
            "get_local_food_portions",
            buildJsonObject { put("p_fdc_id", fdcId) }
        ).decodeList<LocalPortionRow>()

        return FoodDetail(
            fdcId = localRow.fdc_id,
            description = localRow.description,
            caloriesPer100g = localRow.calories_per_100g,
            proteinPer100g = localRow.protein_per_100g,
            fatPer100g = localRow.fat_per_100g,
            fiberPer100g = localRow.fiber_per_100g,
            portions = portions.map { FoodPortion(label = it.label, grams = it.grams) }
        )
    }

    val response = foodRequest {
        httpClient.get {
            url("$BACKEND_BASE_URL/food/$fdcId/portions")
        }.body()
    }
    return json.decodeFromString(response)
}
