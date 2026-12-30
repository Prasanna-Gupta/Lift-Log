package com.asur.gymapp.workout

import com.asur.gymapp.core.Exercise
import com.asur.gymapp.core.fetchAllPages
import com.asur.gymapp.core.logDateForNow
import com.asur.gymapp.core.supabase

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import com.asur.gymapp.core.WorkoutRow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.coroutines.cancellation.CancellationException

/** The whole exercise library, A to Z. Names can repeat, so id settles ties and keeps the pages apart. */
suspend fun fetchExerciseLibrary(): List<Exercise> = fetchAllPages { rows ->
    supabase.postgrest.from("exercises")
        .select {
            order("name", Order.ASCENDING)
            order("id", Order.ASCENDING)
            range(rows)
        }
        .decodeList<Exercise>()
}

@Serializable
private data class TitledWorkoutDate(val title: String, val date: String)

/**
 * Most recent date each workout title was actually trained — i.e. has at least
 * one set — for the current user. Matches on title, same as the template upsert
 * uses for matching, since day-cards aren't otherwise linked to a stable id.
 */
suspend fun fetchLastLoggedDates(): Map<String, String> {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return emptyMap()

    // One row per title, worked out in Postgres (supabase/migrations/0015):
    // fetching the sets themselves stops at the API's 1,000-row limit.
    return supabase.postgrest.from("last_logged_dates")
        .select { filter { eq("user_id", userId) } }
        .decodeList<TitledWorkoutDate>()
        .associate { it.title to it.date }
}

data class TodayLogStatus(val hasLoggedToday: Boolean, val exerciseCount: Int)

/** Exercises actually logged today — i.e. with at least one saved set, not just an open draft. */
suspend fun fetchTodayLogStatus(): TodayLogStatus {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return TodayLogStatus(false, 0)
    val today = logDateForNow()

    val rows = supabase.postgrest.from("workout_sets")
        .select(Columns.raw("exercise_id, workouts!inner(date, user_id)")) {
            filter {
                eq("workouts.user_id", userId)
                eq("workouts.date", today)
            }
        }
        .decodeList<ExerciseIdWithWorkout>()

    val distinctExercises = rows.map { it.exercise_id }.toSet()
    return TodayLogStatus(hasLoggedToday = distinctExercises.isNotEmpty(), exerciseCount = distinctExercises.size)
}

@Serializable
private data class ExerciseIdWithWorkout(val exercise_id: String, val workouts: WorkoutUserDate? = null) {
    @Serializable
    data class WorkoutUserDate(val date: String, val user_id: String)
}

/** The workout is saved first and atomically; refreshing the reusable template is a second, best-effort step. */
data class SaveWorkoutResult(val workoutId: String, val templateUpdated: Boolean)

/**
 * Saves the workout on [logDate]. With [replacingWorkoutId] (the workout this
 * draft already logged that day) it updates that one in place, title included,
 * instead of adding another (supabase/migrations/0007).
 */
suspend fun saveWorkout(
    title: String,
    blocks: List<ExerciseBlock>,
    logDate: String,
    replacingWorkoutId: String?,
): SaveWorkoutResult {
    val setsJson = buildJsonArray {
        setsToSave(blocks).forEach { set ->
            addJsonObject {
                put("exercise_id", set.exerciseId)
                put("set_number", set.setNumber)
                put("weight", set.weight)
                put("reps", set.reps)
            }
        }
    }

    val workout = supabase.postgrest.rpc(
        "update_workout_with_sets",
        buildJsonObject {
            put("p_workout_id", replacingWorkoutId)
            put("p_title", title)
            put("p_date", logDate)
            put("p_sets", setsJson)
        }
    ).decodeAs<WorkoutRow>()

    if (blocks.isEmpty()) return SaveWorkoutResult(workout.id, templateUpdated = true)

    // One atomic RPC (supabase/migrations/0002): the template can never be left half-written.
    val templateUpdated = try {
        supabase.postgrest.rpc(
            "save_workout_template",
            buildJsonObject {
                put("p_name", title)
                put("p_exercise_ids", buildJsonArray { blocks.forEach { add(JsonPrimitive(it.exercise.id)) } })
            }
        )
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }
    return SaveWorkoutResult(workout.id, templateUpdated)
}
