package com.asur.gymapp.profile

import com.asur.gymapp.core.BodyWeightInsert
import com.asur.gymapp.core.BodyWeightRow
import com.asur.gymapp.core.Exercise
import com.asur.gymapp.core.ProgressPhotoInsert
import com.asur.gymapp.core.ProgressPhotoRow
import com.asur.gymapp.core.StreakRow
import com.asur.gymapp.core.TemplateExerciseWithDetails
import com.asur.gymapp.core.UserProfileRow
import com.asur.gymapp.core.UserProfileUpdate
import com.asur.gymapp.core.WorkoutRow
import com.asur.gymapp.core.WorkoutTemplateRow
import com.asur.gymapp.core.logDateForNow
import com.asur.gymapp.core.supabase

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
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
    // Weight first. The profile update is what marks onboarding done, so it
    // goes last: if the weight failed after it, the user was let into the app
    // with no weight, and the diet log asked them to complete a profile that
    // onboarding would never show again. Both steps are safe to repeat.
    supabase.postgrest.from("body_weight_logs").upsert(
        BodyWeightInsert(user_id = userId, weight_kg = weightKg, date = logDateForNow())
    ) { onConflict = "user_id, date" }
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

/** Uploads the file, records it, and returns the stored row. */
suspend fun uploadProgressPhoto(bytes: ByteArray, fileExtension: String): ProgressPhotoRow {
    val userId = supabase.auth.currentUserOrNull()?.id ?: error("Not logged in")
    val path = "$userId/${Clock.System.now().toEpochMilliseconds()}.$fileExtension"
    supabase.storage.from("progress-photos").upload(path, bytes)
    try {
        return supabase.postgrest.from("progress_photos").insert(
            ProgressPhotoInsert(user_id = userId, storage_path = path, date = logDateForNow())
        ) { select() }.decodeSingle<ProgressPhotoRow>()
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

/** How long a signed photo URL stays valid. */
val PhotoUrlLifetime = 1.hours

/**
 * Signed URLs for many photos in one request, keyed by storage path. The
 * screen used to sign each photo with its own request, one after another.
 * A path the server can't sign (its file is gone) is left out rather than
 * failing the whole batch.
 */
suspend fun getPhotoUrls(storagePaths: Collection<String>): Map<String, String> {
    if (storagePaths.isEmpty()) return emptyMap()
    return supabase.storage.from("progress-photos")
        .createSignedUrls(PhotoUrlLifetime, storagePaths)
        .filter { it.error == null }
        .associate { it.path to it.signedURL }
}

/**
 * Removes the row first, then the file. The other order left a row pointing at
 * a deleted file whenever the second step failed, which showed as a broken
 * tile. A leftover file is invisible to the app, so a failed file delete is
 * not reported.
 */
suspend fun deleteProgressPhoto(photoId: String, storagePath: String) {
    supabase.postgrest.from("progress_photos").delete { filter { eq("id", photoId) } }
    try {
        supabase.storage.from("progress-photos").delete(storagePath)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Orphaned file: costs storage, but nothing the user can see or fix.
    }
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
