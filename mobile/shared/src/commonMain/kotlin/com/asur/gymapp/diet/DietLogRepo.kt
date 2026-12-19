package com.asur.gymapp.diet

import com.asur.gymapp.core.DietLogInsert
import com.asur.gymapp.core.DietLogRow
import com.asur.gymapp.core.supabase

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** A food picked on the search screen, before it has a row id or a date. */
data class NewDietEntry(
    val calories: Int,
    val proteinG: Double,
    val fatG: Double?,
    val fiberG: Double?,
    val label: String?,
)

suspend fun fetchDietEntries(date: String): List<DietLogRow> {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return emptyList()
    return supabase.postgrest.from("diet_logs")
        .select {
            filter {
                eq("user_id", userId)
                eq("date", date)
            }
            // Every row shares the same date, so ordering by it (as the screen
            // used to) left the order up to Postgres. Oldest first reads as the
            // day went: breakfast at the top.
            order("created_at", Order.ASCENDING)
        }
        .decodeList<DietLogRow>()
}

/**
 * Inserts the entry and returns the stored row, so the caller can append it
 * without refetching the whole day.
 */
suspend fun insertDietEntry(date: String, entry: NewDietEntry): DietLogRow {
    val userId = supabase.auth.currentUserOrNull()?.id ?: error("Not signed in")
    return supabase.postgrest.from("diet_logs")
        .insert(
            DietLogInsert(
                user_id = userId,
                date = date,
                calories = entry.calories,
                protein_g = entry.proteinG,
                fat_g = entry.fatG,
                fiber_g = entry.fiberG,
                meal_label = entry.label,
            )
        ) { select() }
        .decodeSingle<DietLogRow>()
}

suspend fun deleteDietEntry(id: String) {
    supabase.postgrest.from("diet_logs").delete { filter { eq("id", id) } }
}

suspend fun fetchCaloriesBurned(date: String): Int {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return 0
    return supabase.postgrest.rpc(
        "get_today_calories_burned",
        buildJsonObject {
            put("p_user_id", userId)
            put("p_date", date)
        }
    ).decodeAs<Int>()
}
