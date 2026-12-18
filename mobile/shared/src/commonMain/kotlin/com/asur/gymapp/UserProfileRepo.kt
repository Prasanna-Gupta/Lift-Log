package com.asur.gymapp

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Duration.Companion.hours

suspend fun fetchUserProfile(): UserProfileRow? {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return null
    return supabase.postgrest.from("users")
        .select { filter { eq("id", userId) } }
        .decodeSingleOrNull<UserProfileRow>()
}

suspend fun fetchLatestWeightKg(): Double? {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return null
    val row = supabase.postgrest.from("body_weight_logs")
        .select {
            filter { eq("user_id", userId) }
            order("date", Order.DESCENDING)
            limit(1)
        }
        .decodeSingleOrNull<BodyWeightRow>()
    return row?.weight_kg
}

suspend fun completeOnboarding(
    weightKg: Double,
    heightCm: Double,
    dateOfBirth: String,
    gender: String,
    activityLevel: String,
    goal: String
) {
    val userId = supabase.auth.currentUserOrNull()?.id ?: error("Not logged in")
    supabase.postgrest.from("users").update(
        UserProfileUpdate(
            height_cm = heightCm,
            date_of_birth = dateOfBirth,
            gender = gender,
            activity_level = activityLevel,
            goal = goal,
            onboarding_completed = true
        )
    ) { filter { eq("id", userId) } }
    supabase.postgrest.from("body_weight_logs").upsert(
        BodyWeightInsert(user_id = userId, weight_kg = weightKg, date = logDateForNow())
    ) { onConflict = "user_id, date" }
}

suspend fun fetchStreak(): StreakRow? {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return null
    return supabase.postgrest.from("streaks")
        .select { filter { eq("user_id", userId) } }
        .decodeSingleOrNull<StreakRow>()
}

suspend fun fetchWorkoutCount(): Int {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return 0
    return try {
        // logged_workouts = workouts with at least one set; empty day-cards don't count (migration 0003).
        supabase.postgrest.from("logged_workouts")
            .select { filter { eq("user_id", userId) } }
            .decodeList<WorkoutRow>()
            .size
    } catch (e: Exception) {
        0
    }
}

suspend fun updateNudgeSettings(cutoffTime: String, enabled: Boolean) {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return
    supabase.postgrest.from("users").update(
        buildJsonObject {
            put("nudge_cutoff_time", cutoffTime)
            put("nudge_enabled", enabled)
        }
    ) { filter { eq("id", userId) } }
}

suspend fun updateProfileDetails(weightKg: Double, heightCm: Double, activityLevel: String, goal: String) {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return
    supabase.postgrest.from("users").update(
        UserProfileUpdate(height_cm = heightCm, activity_level = activityLevel, goal = goal)
    ) { filter { eq("id", userId) } }
    supabase.postgrest.from("body_weight_logs").upsert(
        BodyWeightInsert(user_id = userId, weight_kg = weightKg, date = logDateForNow())
    ) { onConflict = "user_id, date" }
}

suspend fun fetchTemplates(): List<WorkoutTemplateRow> {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return emptyList()
    return supabase.postgrest.from("workout_templates")
        .select { filter { eq("user_id", userId) } }
        .decodeList<WorkoutTemplateRow>()
}

suspend fun fetchTemplateExercises(templateId: String): List<Exercise> {
    val rows = supabase.postgrest.from("workout_template_exercises")
        .select(Columns.raw("position, exercises(*)")) {
            filter { eq("template_id", templateId) }
            order("position", Order.ASCENDING)
        }
        .decodeList<TemplateExerciseWithDetails>()
    return rows.mapNotNull { it.exercises }
}

suspend fun fetchProgressPhotos(): List<ProgressPhotoRow> {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return emptyList()
    return supabase.postgrest.from("progress_photos")
        .select {
            filter { eq("user_id", userId) }
            order("date", Order.DESCENDING)
        }
        .decodeList<ProgressPhotoRow>()
}

suspend fun uploadProgressPhoto(bytes: ByteArray, fileExtension: String) {
    val userId = supabase.auth.currentUserOrNull()?.id ?: error("Not logged in")
    val path = "$userId/${Clock.System.now().toEpochMilliseconds()}.$fileExtension"
    supabase.storage.from("progress-photos").upload(path, bytes)
    try {
        supabase.postgrest.from("progress_photos").insert(
            ProgressPhotoInsert(user_id = userId, storage_path = path, date = logDateForNow())
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // The row is what makes the file reachable. Without it the upload is
        // invisible to the app but still fills the project's storage quota,
        // so take the file back out before reporting the failure.
        try {
            supabase.storage.from("progress-photos").delete(path)
        } catch (cleanupError: CancellationException) {
            throw cleanupError
        } catch (cleanupError: Exception) {
            // Nothing more to do; the original failure is the one to report.
        }
        throw e
    }
}

suspend fun getPhotoUrl(storagePath: String): String {
    return supabase.storage.from("progress-photos").createSignedUrl(storagePath, 1.hours)
}

suspend fun deleteProgressPhoto(photoId: String, storagePath: String) {
    supabase.storage.from("progress-photos").delete(storagePath)
    supabase.postgrest.from("progress_photos").delete { filter { eq("id", photoId) } }
}

suspend fun updateFeedVisibility(visible: Boolean) {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return
    supabase.postgrest.from("users").update(
        buildJsonObject { put("feed_visible", visible) }
    ) { filter { eq("id", userId) } }
}

suspend fun fetchWorkoutDatesLastNDays(days: Int): Set<String> {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return emptySet()
    val today = LocalDate.parse(logDateForNow())
    val cutoff = today.minus(DatePeriod(days = days - 1)).toString()

    return supabase.postgrest.from("logged_workouts")
        .select {
            filter {
                eq("user_id", userId)
                gte("date", cutoff)
            }
        }
        .decodeList<WorkoutRow>()
        .map { it.date }
        .toSet()
}

suspend fun fetchGroupStatus(): List<Pair<UserProfileRow, Boolean>> {
    val today = logDateForNow()
    val users = supabase.postgrest.from("users")
        .select { filter { eq("feed_visible", true) } }
        .decodeList<UserProfileRow>()

    val activeIds = supabase.postgrest.from("logged_workouts")
        .select { filter { eq("date", today) } }
        .decodeList<WorkoutRow>()
        .map { it.user_id }
        .toSet()

    return users.map { it to (it.id in activeIds) }
}

suspend fun updateFeedVisibleWorkouts(visible: Boolean) {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return
    supabase.postgrest.from("users").update(
        buildJsonObject { put("feed_visible_workouts", visible) }
    ) { filter { eq("id", userId) } }
}

suspend fun updateFeedVisibleDiet(visible: Boolean) {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return
    supabase.postgrest.from("users").update(
        buildJsonObject { put("feed_visible_diet", visible) }
    ) { filter { eq("id", userId) } }
}

suspend fun updateFeedVisibleCardio(visible: Boolean) {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return
    supabase.postgrest.from("users").update(
        buildJsonObject { put("feed_visible_cardio", visible) }
    ) { filter { eq("id", userId) } }
}

suspend fun updateShowInStatusRow(visible: Boolean) {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return
    supabase.postgrest.from("users").update(
        buildJsonObject { put("show_in_status_row", visible) }
    ) { filter { eq("id", userId) } }
}

suspend fun updateShowOnLeaderboard(visible: Boolean) {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return
    supabase.postgrest.from("users").update(
        buildJsonObject { put("show_on_leaderboard", visible) }
    ) { filter { eq("id", userId) } }
}