package com.asur.gymapp.feed

import com.asur.gymapp.core.DietLogRow
import com.asur.gymapp.core.SetWithExercise
import com.asur.gymapp.core.UserProfileRow
import com.asur.gymapp.core.supabase

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.serialization.Serializable

@Serializable
data class WorkoutDetailHeader(
    val id: String,
    val title: String? = null,
    val date: String,
    val user_id: String
)

suspend fun fetchWorkoutDetail(workoutId: String): Pair<WorkoutDetailHeader, UserProfileRow?>? {
    val workout = supabase.postgrest.from("workouts")
        .select { filter { eq("id", workoutId) } }
        .decodeSingleOrNull<WorkoutDetailHeader>() ?: return null
    val owner = supabase.postgrest.from("users")
        .select { filter { eq("id", workout.user_id) } }
        .decodeSingleOrNull<UserProfileRow>()
    return workout to owner
}

suspend fun fetchWorkoutSetsDetail(workoutId: String): List<SetWithExercise> {
    return supabase.postgrest.from("workout_sets")
        .select(Columns.raw("*, exercises(name, muscle_group)")) {
            filter { eq("workout_id", workoutId) }
        }
        .decodeList<SetWithExercise>()
}

suspend fun fetchDietLogDetail(dietLogId: String): Pair<DietLogRow, UserProfileRow?>? {
    val log = supabase.postgrest.from("diet_logs")
        .select { filter { eq("id", dietLogId) } }
        .decodeSingleOrNull<DietLogRow>() ?: return null
    val owner = supabase.postgrest.from("users")
        .select { filter { eq("id", log.user_id) } }
        .decodeSingleOrNull<UserProfileRow>()
    return log to owner
}

suspend fun fetchCardioSession(sessionId: String): CardioSessionRow? =
    supabase.postgrest.from("cardio_sessions")
        .select { filter { eq("id", sessionId) } }
        .decodeSingleOrNull<CardioSessionRow>()

suspend fun fetchUserProfile(userId: String): UserProfileRow? =
    supabase.postgrest.from("users")
        .select { filter { eq("id", userId) } }
        .decodeSingleOrNull<UserProfileRow>()

/** The user's sessions dated [from] to [to], both inclusive (ISO dates). Row-level security hides a friend's when their Cardio switch is off. */
suspend fun fetchCardioSessionsBetween(userId: String, from: String, to: String): List<CardioSessionRow> =
    supabase.postgrest.from("cardio_sessions")
        .select {
            filter {
                eq("user_id", userId)
                gte("date", from)
                lte("date", to)
            }
        }
        .decodeList<CardioSessionRow>()
