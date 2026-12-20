package com.asur.gymapp.progress

import com.asur.gymapp.core.ExerciseNameOnly
import com.asur.gymapp.core.SetWithExercise
import com.asur.gymapp.core.WorkoutRow

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * summarizeProgress produces every number on the progress screen. These tests
 * pin it with a small hand-built history on Thursday 17 Dec 2026, a week that
 * starts on Monday 14 Dec, in a month whose first week starts on Monday 30 Nov.
 */
class ProgressSummaryTest {

    private val today = LocalDate(2026, 12, 17)

    private fun workout(id: String, date: String) = WorkoutRow(id = id, user_id = "u", date = date)

    private fun set(workout: String, exercise: String, weight: Double, reps: Int) = SetWithExercise(
        workout_id = workout,
        exercise_id = exercise,
        weight = weight,
        reps = reps,
        exercises = ExerciseNameOnly(exercise.replaceFirstChar { it.uppercase() }),
    )

    private val workouts = listOf(
        workout("w1", "2026-12-15"), // this week
        workout("w2", "2026-12-09"), // last week
        workout("w3", "2026-11-20"), // last month
        workout("w4", "2026-12-16"), // a day card with no sets
    )

    private val sets = listOf(
        set("w1", "bench", 110.0, 5), // 550
        set("w1", "squat", 140.0, 3), // 420
        set("w2", "bench", 105.0, 2), // 210
        set("w3", "squat", 150.0, 1), // 150
        set("w3", "pullup", 0.0, 10), // bodyweight: no volume, no record
    )

    private val summary = summarizeProgress(workouts, sets, emptyList(), today)

    @Test
    fun volumeIsSplitByWeekAndMonth() {
        assertEquals(970.0, summary.volumeThisWeek)
        assertEquals(210.0, summary.volumeLastWeek)
        assertEquals(1180.0, summary.volumeThisMonth)
        assertEquals(1330.0, summary.totalVolumeAllTime)
    }

    @Test
    fun dayCardsWithoutSetsAreNotWorkouts() {
        assertEquals(1, summary.workoutsThisWeek)
        assertEquals(2, summary.workoutsThisMonth)
    }

    @Test
    fun recordsAreTheHeaviestSetPerExerciseHeaviestFirst() {
        assertEquals(listOf("Squat" to 150.0, "Bench" to 110.0), summary.prs.map { it.exerciseName to it.weight })
        assertEquals(LocalDate(2026, 11, 20), summary.prs[0].achievedOn)
        assertEquals(1, summary.prsSetThisWeek, "only the bench record is from this week")
    }

    @Test
    fun monthChartHasEveryWeekIncludingEmptyOnes() {
        assertEquals(
            listOf(
                LocalDate(2026, 11, 30) to 0.0,
                LocalDate(2026, 12, 7) to 210.0,
                LocalDate(2026, 12, 14) to 970.0,
            ),
            summary.weeklyVolumeThisMonth,
        )
    }

    @Test
    fun allTimeChartIsByMonth() {
        assertEquals(
            listOf(LocalDate(2026, 11, 1) to 150.0, LocalDate(2026, 12, 1) to 1180.0),
            summary.monthlyVolumeAllTime,
        )
    }

    @Test
    fun weekChartRunsMondayToSunday() {
        val bars = weekChartBars(summary)
        assertEquals(7, bars.size)
        assertEquals(LocalDate(2026, 12, 14), bars.first().first)
        assertEquals(LocalDate(2026, 12, 20), bars.last().first)
        assertEquals(listOf(0.0, 970.0, 0.0, 0.0, 0.0, 0.0, 0.0), bars.map { it.second })
    }

    @Test
    fun noWorkoutsKeepsTheWeightsAndTheDay() {
        val weights = listOf(LocalDate(2026, 12, 1) to 80.0)
        val empty = summarizeProgress(emptyList(), emptyList(), weights, today)
        assertEquals(weights, empty.weightHistory)
        assertEquals(today, empty.today)
        assertEquals(0.0, empty.totalVolumeAllTime)
    }

    @Test
    fun weightRangesCountBackFromTheSummarysDay() {
        val history = listOf(
            LocalDate(2026, 11, 1) to 80.0,
            LocalDate(2026, 12, 10) to 79.0,
            LocalDate(2026, 12, 12) to 78.5,
            LocalDate(2026, 12, 17) to 78.0,
        )
        val s = summarizeProgress(workouts, sets, history, today)
        assertEquals(listOf(78.5, 78.0), weightsInRange(s, ProgressRange.WEEK).map { it.second })
        assertEquals(listOf(79.0, 78.5, 78.0), weightsInRange(s, ProgressRange.MONTH).map { it.second })
        assertEquals(4, weightsInRange(s, ProgressRange.ALL).size)
    }

    @Test
    fun aTiedRecordKeepsTheDateItWasFirstSet() {
        val tied = summarizeProgress(
            listOf(workout("new", "2026-12-15"), workout("old", "2026-11-20")),
            // This week's set only matches November's, and the database may return it first.
            listOf(set("new", "deadlift", 180.0, 3), set("old", "deadlift", 180.0, 3)),
            emptyList(), today,
        )
        assertEquals(LocalDate(2026, 11, 20), tied.prs.single().achievedOn)
        assertEquals(0, tied.prsSetThisWeek)
    }

    @Test
    fun atTheSameWeightMoreRepsIsTheRecord() {
        val s = summarizeProgress(
            listOf(workout("a", "2026-12-01"), workout("b", "2026-12-15")),
            listOf(set("a", "bench", 100.0, 3), set("b", "bench", 100.0, 6)),
            emptyList(), today,
        )
        assertEquals(6, s.prs.single().reps)
        assertEquals(1, s.prsSetThisWeek)
    }

    @Test
    fun lastWeekIsComparedUpToTheSameWeekday() {
        // Thursday 17 Dec: last week counts Mon 7 to Thu 10 only.
        val s = summarizeProgress(
            listOf(workout("this", "2026-12-15"), workout("wed", "2026-12-09"), workout("sat", "2026-12-12")),
            listOf(set("this", "bench", 100.0, 5), set("wed", "bench", 100.0, 4), set("sat", "bench", 100.0, 10)),
            emptyList(), today,
        )
        assertEquals(1400.0, s.volumeLastWeek)
        assertEquals(400.0, s.volumeLastWeekToDate)
        assertEquals(25, weekOverWeekPercent(s))
    }

    @Test
    fun noComparisonWithoutLastWeekVolume() {
        assertEquals(null, weekOverWeekPercent(summarizeProgress(
            listOf(workout("this", "2026-12-15")), listOf(set("this", "bench", 100.0, 5)), emptyList(), today,
        )))
    }

    @Test
    fun workoutsDatedAfterTodayAreNotCountedYet() {
        val s = summarizeProgress(
            listOf(workout("today", "2026-12-17"), workout("sat", "2026-12-19")),
            listOf(set("today", "bench", 100.0, 5), set("sat", "bench", 100.0, 5)),
            emptyList(), today,
        )
        assertEquals(500.0, s.volumeThisWeek)
        assertEquals(1, s.workoutsThisWeek)
    }
}
