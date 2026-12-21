package com.asur.gymapp.progress

import com.asur.gymapp.core.ExerciseNameOnly
import com.asur.gymapp.core.SetWithExercise
import com.asur.gymapp.core.WorkoutRow

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Tappable bars on the progress chart. Thursday 17 Dec 2026: the week starts
 * Mon 14 Dec, and the month's first week starts Mon 30 Nov.
 */
class VolumeBreakdownTest {

    private val today = LocalDate(2026, 12, 17)

    private fun workout(id: String, date: String, title: String? = null) =
        WorkoutRow(id = id, user_id = "u", date = date, title = title)

    private fun set(workout: String, exercise: String, weight: Double?, reps: Int?) = SetWithExercise(
        workout_id = workout,
        exercise_id = exercise,
        weight = weight,
        reps = reps,
        exercises = ExerciseNameOnly(exercise.replaceFirstChar { it.uppercase() }),
    )

    private val summary = summarizeProgress(
        workouts = listOf(
            workout("mon", "2026-12-14", "Push day"),
            workout("tue", "2026-12-15", "Pull day"),
            workout("tue2", "2026-12-15", ""),
            workout("prev", "2026-12-08", "Legs"),
            workout("nov", "2026-11-20"),
            workout("future", "2026-12-19", "Later"),
            workout("empty", "2026-12-16", "Nothing"),
        ),
        sets = listOf(
            set("mon", "bench", 60.0, 10), // 600
            set("mon", "bench", 65.0, 8), // 520
            set("mon", "dips", null, 12), // bodyweight
            set("mon", "dips", null, 0), // no reps: not a set
            set("tue", "row", 50.0, 10), // 500
            set("tue2", "curl", 15.0, 10), // 150
            set("prev", "squat", 100.0, 5), // 500
            set("nov", "squat", 90.0, 5), // 450
            set("future", "bench", 100.0, 1),
        ),
        weightHistory = emptyList(),
        today = today,
    )

    @Test
    fun loggedWorkoutsSkipEmptyAndFutureOnes() {
        assertEquals(listOf("nov", "prev", "mon", "tue", "tue2"), summary.loggedWorkouts.map { it.id })
        val mon = summary.loggedWorkouts.first { it.id == "mon" }
        assertEquals(3, mon.sets)
        assertEquals(1120.0, mon.volume)
        val bench = mon.exercises.first { it.name == "Bench" }
        assertEquals(2, bench.sets)
        assertEquals(65.0, bench.bestWeight)
        assertNull(summary.loggedWorkouts.first { it.id == "tue2" }.title)
    }

    @Test
    fun weekBarsAreDaysWithVolumeAndSets() {
        val bars = volumeBars(summary, ProgressRange.WEEK)
        assertEquals(7, bars.size)
        assertEquals(LocalDate(2026, 12, 14), bars[0].start)
        assertEquals(1120.0, bars[0].volume)
        assertEquals(3, bars[0].sets)
        assertEquals(650.0, bars[1].volume)
        assertEquals(2, bars[1].sets)
        assertEquals(0, bars[5].sets) // the future workout isn't counted
    }

    @Test
    fun monthBarsStayInsideTheMonthAndBeforeToday() {
        val bars = volumeBars(summary, ProgressRange.MONTH)
        assertEquals(LocalDate(2026, 12, 1), bars[0].start)
        assertEquals(LocalDate(2026, 12, 6), bars[0].end)
        assertEquals(LocalDate(2026, 12, 7), bars[1].start)
        assertEquals(LocalDate(2026, 12, 13), bars[1].end)
        assertEquals(1, bars[1].sets)
        assertEquals(today, bars.last().end)
        assertEquals(5, bars.last().sets)
    }

    @Test
    fun allTimeBarsAreMonths() {
        val bars = volumeBars(summary, ProgressRange.ALL)
        assertEquals(listOf(LocalDate(2026, 11, 1), LocalDate(2026, 12, 1)), bars.map { it.start })
        assertEquals(LocalDate(2026, 11, 30), bars[0].end)
        assertEquals(1, bars[0].sets)
        assertEquals(today, bars[1].end)
    }

    @Test
    fun breakdownMergesExercisesAndListsWorkoutsNewestFirst() {
        val week = volumeBars(summary, ProgressRange.MONTH).last()
        val b = volumeBreakdown(summary, week)
        assertEquals(listOf("tue", "tue2", "mon"), b.workouts.map { it.id })
        assertEquals("Bench", b.exercises.first().name)
        assertEquals(listOf("Bench", "Row", "Curl", "Dips"), b.exercises.map { it.name })
    }

    @Test
    fun headlines() {
        val week = volumeBars(summary, ProgressRange.WEEK)
        assertEquals("MONDAY, DEC 14", barHeadline(week[0], ProgressRange.WEEK))
        val month = volumeBars(summary, ProgressRange.MONTH)
        assertEquals("DEC 1 – 6", barHeadline(month[0], ProgressRange.MONTH))
        assertEquals("DEC 14 – 17", barHeadline(month.last(), ProgressRange.MONTH))
        val crossing = VolumeBar(LocalDate(2026, 11, 30), LocalDate(2026, 12, 6), 0.0, 0)
        assertEquals("NOV 30 – DEC 6", barHeadline(crossing, ProgressRange.MONTH))
        assertEquals("NOVEMBER 2026", barHeadline(volumeBars(summary, ProgressRange.ALL)[0], ProgressRange.ALL))
    }

    @Test
    fun chips() {
        val week = volumeBars(summary, ProgressRange.WEEK)
        val mon = volumeBreakdown(summary, week[0])
        assertEquals("Push day", barChip(mon, null, ProgressRange.WEEK, VolumeMetric.VOLUME))
        val tue = volumeBreakdown(summary, week[1])
        assertEquals("2 workouts", barChip(tue, week[0], ProgressRange.WEEK, VolumeMetric.VOLUME))

        val month = volumeBars(summary, ProgressRange.MONTH)
        val last = volumeBreakdown(summary, month.last())
        // 1770 kg against 500 kg the week before.
        assertEquals("+254% vs week before", barChip(last, month[month.lastIndex - 1], ProgressRange.MONTH, VolumeMetric.VOLUME))
        // 5 sets against 1.
        assertEquals("+400% vs week before", barChip(last, month[month.lastIndex - 1], ProgressRange.MONTH, VolumeMetric.SETS))
        val first = volumeBreakdown(summary, month[1])
        assertEquals("1 workout", barChip(first, month[0], ProgressRange.MONTH, VolumeMetric.VOLUME))
        val down = volumeBreakdown(summary, VolumeBar(LocalDate(2026, 12, 7), LocalDate(2026, 12, 13), 500.0, 1))
        assertEquals("−50% vs month before", barChip(down, VolumeBar(LocalDate(2026, 11, 1), LocalDate(2026, 11, 30), 1000.0, 2), ProgressRange.ALL, VolumeMetric.VOLUME))
    }

    @Test
    fun lines() {
        assertEquals("2 sets · best 65 kg", exerciseLine(ExerciseVolume("Bench", 2, 1120.0, 65.0)))
        assertEquals("1 set · best 22.5 kg", exerciseLine(ExerciseVolume("Press", 1, 225.0, 22.5)))
        assertEquals("3 sets", exerciseLine(ExerciseVolume("Dips", 3, 0.0, 0.0)))
        val mon = summary.loggedWorkouts.first { it.id == "mon" }
        assertEquals("Mon, Dec 14 · 3 sets", workoutLine(mon))
        assertEquals("1,520", metricValue(1520.0, 16, VolumeMetric.VOLUME))
        assertEquals("16", metricValue(1520.0, 16, VolumeMetric.SETS))
        assertEquals("1.5k", barValueLabel(VolumeBar(today, today, 1520.0, 16), VolumeMetric.VOLUME))
        assertEquals("16", barValueLabel(VolumeBar(today, today, 1520.0, 16), VolumeMetric.SETS))
    }
}
