package com.asur.gymapp.progress

import com.asur.gymapp.core.BodyWeightInsert
import com.asur.gymapp.core.BodyWeightRow
import com.asur.gymapp.core.SetWithExercise
import com.asur.gymapp.core.WorkoutRow
import com.asur.gymapp.core.fetchAllForIds
import com.asur.gymapp.core.logDateForNow
import com.asur.gymapp.core.supabase

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus

data class ExercisePR(
    val exerciseName: String,
    val weight: Double,
    val reps: Int,
    val estimated1RM: Double,
    val achievedOn: LocalDate?
)

data class ProgressSummary(
    val prs: List<ExercisePR>,
    val totalVolumeAllTime: Double,
    val volumeThisWeek: Double,
    val volumeLastWeek: Double,
    /** Last week up to the same weekday as today, so "vs last week" compares like with like. */
    val volumeLastWeekToDate: Double,
    val volumeThisMonth: Double,
    val workoutsThisWeek: Int,
    val workoutsThisMonth: Int,
    val dailyVolumeLast7: Map<LocalDate, Double>,
    val weeklyVolumeThisMonth: List<Pair<LocalDate, Double>>,
    val monthlyVolumeAllTime: List<Pair<LocalDate, Double>>,
    val prsSetThisWeek: Int,
    val weightHistory: List<Pair<LocalDate, Double>>,
    /** The log date the summary was computed for, so the screen's charts agree with it. */
    val today: LocalDate,
    /** Workouts with at least one set, up to [today], oldest first: what a tapped bar opens. */
    val loggedWorkouts: List<LoggedWorkout> = emptyList(),
)

/** One exercise inside a workout (or merged across several): its sets, volume and heaviest set. */
data class ExerciseVolume(
    val name: String,
    val sets: Int,
    val volume: Double,
    val bestWeight: Double,
)

/** A logged workout with its exercises in the order they were first done. */
data class LoggedWorkout(
    val id: String,
    val date: LocalDate,
    val title: String?,
    val exercises: List<ExerciseVolume>,
) {
    val sets: Int get() = exercises.sumOf { it.sets }
    val volume: Double get() = exercises.sumOf { it.volume }
}

private val emptySummary = ProgressSummary(
    prs = emptyList(),
    totalVolumeAllTime = 0.0,
    volumeThisWeek = 0.0,
    volumeLastWeek = 0.0,
    volumeLastWeekToDate = 0.0,
    volumeThisMonth = 0.0,
    workoutsThisWeek = 0,
    workoutsThisMonth = 0,
    dailyVolumeLast7 = emptyMap(),
    weeklyVolumeThisMonth = emptyList(),
    monthlyVolumeAllTime = emptyList(),
    prsSetThisWeek = 0,
    weightHistory = emptyList(),
    today = LocalDate(1970, 1, 1),
)

// Epley formula — standard, simple estimated 1RM calculation
internal fun estimated1RM(weight: Double, reps: Int): Double =
    if (reps <= 1) weight else weight * (1 + reps / 30.0)

private fun wt(s: SetWithExercise): Double = s.weight ?: 0.0
private fun rp(s: SetWithExercise): Int = s.reps ?: 0

/** Monday-start week. For Sunday-start, use `day.dayOfWeek.value % 7`. */
internal fun startOfWeek(day: LocalDate): LocalDate =
    day.minus(DatePeriod(days = day.dayOfWeek.isoDayNumber - 1))

internal fun startOfMonth(day: LocalDate): LocalDate =
    LocalDate(day.year, day.month.number, 1)

suspend fun fetchProgressSummary(today: LocalDate = LocalDate.parse(logDateForNow())): ProgressSummary {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return emptySummary.copy(today = today)
    return coroutineScope {
        // Independent of the workouts, so fetched alongside them rather than first.
        val weightHistory = async { fetchWeightHistory() }

        val workouts = supabase.postgrest.from("logged_workouts")
            .select { filter { eq("user_id", userId) } }
            .decodeList<WorkoutRow>()

        // Batched so the request URL can't overflow as workout history grows, and
        // split further when a batch has more sets than one response can hold.
        val sets = fetchAllForIds(workouts.map { it.id }, batchSize = 40) { batch ->
            supabase.postgrest.from("workout_sets")
                .select(Columns.raw("*, exercises(name)")) {
                    filter { isIn("workout_id", batch) }
                }
                .decodeList<SetWithExercise>()
        }

        summarizeProgress(workouts, sets, weightHistory.await(), today)
    }
}

/**
 * Everything the progress screen shows, computed from raw rows. Pure: the
 * network calls live in [fetchProgressSummary], so this can be tested with
 * hand-built workouts and a fixed [today].
 */
fun summarizeProgress(
    workouts: List<WorkoutRow>,
    sets: List<SetWithExercise>,
    weightHistory: List<Pair<LocalDate, Double>>,
    today: LocalDate,
): ProgressSummary {
    if (workouts.isEmpty()) return emptySummary.copy(weightHistory = weightHistory, today = today)

    val workoutDateById = workouts.mapNotNull { w ->
        runCatching { LocalDate.parse(w.date) }.getOrNull()?.let { w.id to it }
    }.toMap()

    // [today] carries the 4 AM day-boundary rule from logDateForNow().
    val weekStart = startOfWeek(today)
    val lastWeekStart = weekStart.minus(DatePeriod(days = 7))
    val monthStart = startOfMonth(today)
    val chartStart = weekStart

    fun dateOf(s: SetWithExercise): LocalDate? = workoutDateById[s.workout_id]

    // The record is the heaviest set; at equal weight, the one with more reps;
    // at equal both, the first time it was done. Before, a tie went to whichever
    // row the database returned first, so a set that only matched an old record
    // could show as a NEW record this week, and the date could be wrong.
    val prs = sets
        .filter { wt(it) > 0.0 && rp(it) > 0 }
        .groupBy { it.exercise_id }
        .mapNotNull { (_, exerciseSets) ->
            val best = exerciseSets.minWithOrNull(
                compareByDescending<SetWithExercise> { wt(it) }
                    .thenByDescending { rp(it) }
                    .thenBy { dateOf(it) ?: LocalDate(9999, 12, 31) }
            ) ?: return@mapNotNull null
            val name = best.exercises?.name ?: return@mapNotNull null
            ExercisePR(
                exerciseName = name,
                weight = wt(best),
                reps = rp(best),
                estimated1RM = estimated1RM(wt(best), rp(best)),
                achievedOn = dateOf(best)
            )
        }
        .sortedByDescending { it.weight }

    val dailyVolume = mutableMapOf<LocalDate, Double>()
    val weekBuckets = mutableMapOf<LocalDate, Double>()
    val monthBuckets = mutableMapOf<LocalDate, Double>()
    var totalVolume = 0.0
    var volumeThisWeek = 0.0
    var volumeLastWeek = 0.0
    var volumeLastWeekToDate = 0.0
    val sameDayLastWeek = today.minus(DatePeriod(days = 7))
    var volumeThisMonth = 0.0

    for (s in sets) {
        val v = wt(s) * rp(s)
        totalVolume += v
        val d = dateOf(s) ?: continue

        if (d >= weekStart && d <= today) volumeThisWeek += v
        if (d >= lastWeekStart && d < weekStart) volumeLastWeek += v
        if (d >= lastWeekStart && d <= sameDayLastWeek) volumeLastWeekToDate += v
        if (d >= monthStart && d <= today) volumeThisMonth += v
        if (d >= chartStart && d <= today) dailyVolume[d] = (dailyVolume[d] ?: 0.0) + v

        // Future-dated sets stay out of the bars, as they do from the totals.
        if (d > today) continue
        if (d >= monthStart) {
            val wk = startOfWeek(d)
            weekBuckets[wk] = (weekBuckets[wk] ?: 0.0) + v
        }
        val mo = startOfMonth(d)
        monthBuckets[mo] = (monthBuckets[mo] ?: 0.0) + v
    }

    // Gaps filled so chart axes stay continuous instead of collapsing.
    val weeklyVolumeThisMonth = buildList {
        var cursor = startOfWeek(monthStart)
        while (cursor <= today) {
            add(cursor to (weekBuckets[cursor] ?: 0.0))
            cursor = cursor.plus(DatePeriod(days = 7))
        }
    }

    val monthlyVolumeAllTime = buildList {
        var cursor = monthBuckets.keys.minOrNull() ?: monthStart
        while (cursor <= monthStart) {
            add(cursor to (monthBuckets[cursor] ?: 0.0))
            cursor = cursor.plus(DatePeriod(months = 1))
        }
    }.takeLast(12)

    val loggedWorkouts = buildLoggedWorkouts(workouts, sets, workoutDateById, today)

    // Empty day-cards (workouts rows with no sets) must not count as workouts.
    val workoutIdsWithSets = sets.map { it.workout_id }.toSet()
    val loggedDates = workoutDateById.filterKeys { it in workoutIdsWithSets }.values

    return ProgressSummary(
        prs = prs,
        totalVolumeAllTime = totalVolume,
        volumeThisWeek = volumeThisWeek,
        volumeLastWeek = volumeLastWeek,
        volumeLastWeekToDate = volumeLastWeekToDate,
        volumeThisMonth = volumeThisMonth,
        workoutsThisWeek = loggedDates.count { it >= weekStart && it <= today },
        workoutsThisMonth = loggedDates.count { it >= monthStart && it <= today },
        dailyVolumeLast7 = dailyVolume,
        weeklyVolumeThisMonth = weeklyVolumeThisMonth,
        monthlyVolumeAllTime = monthlyVolumeAllTime,
        prsSetThisWeek = prs.count { isNewThisWeek(it, today) },
        weightHistory = weightHistory,
        today = today,
        loggedWorkouts = loggedWorkouts,
    )
}

/**
 * Each workout that has sets and isn't dated after [today], with its sets
 * grouped by exercise. Volume is weight × reps, as everywhere on this screen;
 * a set counts when it has reps, so bodyweight sets count as sets too.
 */
private fun buildLoggedWorkouts(
    workouts: List<WorkoutRow>,
    sets: List<SetWithExercise>,
    workoutDateById: Map<String, LocalDate>,
    today: LocalDate,
): List<LoggedWorkout> {
    val setsByWorkout = sets.filter { rp(it) > 0 }.groupBy { it.workout_id }
    return workouts.mapNotNull { w ->
        val date = workoutDateById[w.id]?.takeIf { it <= today } ?: return@mapNotNull null
        val workoutSets = setsByWorkout[w.id].orEmpty()
        if (workoutSets.isEmpty()) return@mapNotNull null
        val exercises = workoutSets
            .groupBy { it.exercise_id }
            .map { (_, exerciseSets) ->
                ExerciseVolume(
                    name = exerciseSets.firstNotNullOfOrNull { it.exercises?.name } ?: "Exercise",
                    sets = exerciseSets.size,
                    volume = exerciseSets.sumOf { wt(it) * rp(it) },
                    bestWeight = exerciseSets.maxOf { wt(it) },
                )
            }
        LoggedWorkout(id = w.id, date = date, title = w.title?.takeIf { it.isNotBlank() }, exercises = exercises)
    }.sortedBy { it.date }
}

suspend fun fetchWeightHistory(): List<Pair<LocalDate, Double>> {
    val userId = supabase.auth.currentUserOrNull()?.id ?: return emptyList()
    return supabase.postgrest.from("body_weight_logs")
        .select {
            filter { eq("user_id", userId) }
            order("date", io.github.jan.supabase.postgrest.query.Order.ASCENDING)
        }
        .decodeList<BodyWeightRow>()
        .mapNotNull { row -> runCatching { LocalDate.parse(row.date) }.getOrNull()?.let { it to row.weight_kg } }
}

suspend fun logWeightQuick(weightKg: Double) {
    val userId = supabase.auth.currentUserOrNull()?.id ?: error("Not logged in")
    supabase.postgrest.from("body_weight_logs")
        .upsert(BodyWeightInsert(user_id = userId, weight_kg = weightKg, date = logDateForNow())) {
            onConflict = "user_id, date"
        }
}
