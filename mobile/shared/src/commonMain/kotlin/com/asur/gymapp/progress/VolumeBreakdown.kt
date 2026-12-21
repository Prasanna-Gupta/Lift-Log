package com.asur.gymapp.progress

import com.asur.gymapp.core.formatThousands
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlin.math.roundToInt

/** What the bars on the Progress chart measure. */
enum class VolumeMetric(val label: String) { VOLUME("Volume"), SETS("Sets") }

/** One bar: a day (Week), a week (Month) or a month (All time), first to last day inclusive. */
data class VolumeBar(
    val start: LocalDate,
    val end: LocalDate,
    val volume: Double,
    val sets: Int,
) {
    fun value(metric: VolumeMetric): Double = when (metric) {
        VolumeMetric.VOLUME -> volume
        VolumeMetric.SETS -> sets.toDouble()
    }
}

/** What a tapped bar opens: its workouts, and their exercises merged by name. */
data class VolumeBreakdown(
    val bar: VolumeBar,
    /** Newest first. */
    val workouts: List<LoggedWorkout>,
    /** Heaviest volume first. */
    val exercises: List<ExerciseVolume>,
)

/**
 * The chart's bars for a range. Volume comes from the summary's own totals so
 * the bars always agree with the number above them; sets are counted from the
 * logged workouts over the same days. A Month bar covers only the days of its
 * week that fall in this month and aren't in the future, matching its volume.
 */
fun volumeBars(summary: ProgressSummary, range: ProgressRange): List<VolumeBar> {
    val today = summary.today
    val buckets: List<Triple<LocalDate, LocalDate, Double>> = when (range) {
        ProgressRange.WEEK -> weekChartBars(summary).map { (day, v) -> Triple(day, day, v) }
        ProgressRange.MONTH -> {
            val monthStart = startOfMonth(today)
            summary.weeklyVolumeThisMonth.map { (weekStart, v) ->
                Triple(
                    maxOf(weekStart, monthStart),
                    minOf(weekStart.plus(DatePeriod(days = 6)), today),
                    v,
                )
            }
        }
        ProgressRange.ALL -> summary.monthlyVolumeAllTime.map { (monthStart, v) ->
            Triple(
                monthStart,
                minOf(monthStart.plus(DatePeriod(months = 1)).minus(DatePeriod(days = 1)), today),
                v,
            )
        }
    }
    return buckets.map { (start, end, volume) ->
        VolumeBar(
            start = start,
            end = end,
            volume = volume,
            sets = summary.loggedWorkouts.filter { it.date in start..end }.sumOf { it.sets },
        )
    }
}

/** The workouts and exercises inside one bar. */
fun volumeBreakdown(summary: ProgressSummary, bar: VolumeBar): VolumeBreakdown {
    val workouts = summary.loggedWorkouts.filter { it.date in bar.start..bar.end }
    val exercises = workouts
        .flatMap { it.exercises }
        .groupBy { it.name }
        .map { (name, list) ->
            ExerciseVolume(
                name = name,
                sets = list.sumOf { it.sets },
                volume = list.sumOf { it.volume },
                bestWeight = list.maxOf { it.bestWeight },
            )
        }
        .sortedByDescending { it.volume }
    return VolumeBreakdown(bar = bar, workouts = workouts.sortedByDescending { it.date }, exercises = exercises)
}

/** Card label for a tapped bar: "SATURDAY, DEC 19", "DEC 7 – 13", "NOV 30 – DEC 6", "DECEMBER 2026". */
fun barHeadline(bar: VolumeBar, range: ProgressRange): String = when (range) {
    ProgressRange.WEEK -> "${dayName(bar.start.dayOfWeek)}, ${shortDate(bar.start)}".uppercase()
    ProgressRange.MONTH -> when {
        bar.start == bar.end -> shortDate(bar.start).uppercase()
        bar.start.month == bar.end.month -> "${shortDate(bar.start)} – ${bar.end.day}".uppercase()
        else -> "${shortDate(bar.start)} – ${shortDate(bar.end)}".uppercase()
    }
    ProgressRange.ALL -> "${monthName(bar.start.month.number)} ${bar.start.year}".uppercase()
}

/**
 * Chip for a tapped bar. A day shows its workout's name ("Push day"), or how
 * many workouts it had. A week or month compares with the bar before it
 * ("+36% vs week before") when that one had something, else counts workouts.
 */
fun barChip(
    breakdown: VolumeBreakdown,
    previous: VolumeBar?,
    range: ProgressRange,
    metric: VolumeMetric,
): String? {
    val workouts = breakdown.workouts
    if (range == ProgressRange.WEEK) {
        return when {
            workouts.isEmpty() -> null
            workouts.size == 1 -> workouts.single().title ?: "1 workout"
            else -> "${workouts.size} workouts"
        }
    }
    val before = previous?.value(metric) ?: 0.0
    if (before > 0.0) {
        val percent = ((breakdown.bar.value(metric) - before) / before * 100).roundToInt()
        val sign = if (percent >= 0) "+" else "−"
        val period = if (range == ProgressRange.MONTH) "week" else "month"
        return "$sign${kotlin.math.abs(percent)}% vs $period before"
    }
    return when (workouts.size) {
        0 -> null
        1 -> "1 workout"
        else -> "${workouts.size} workouts"
    }
}

/** The number over a tapped bar: "1.5k" for volume, "16" for sets. */
fun barValueLabel(bar: VolumeBar, metric: VolumeMetric): String = when (metric) {
    VolumeMetric.VOLUME -> compactVolume(bar.volume)
    VolumeMetric.SETS -> bar.sets.toString()
}

/** "4 sets · best 60 kg"; bodyweight-only exercises leave the best out. */
fun exerciseLine(exercise: ExerciseVolume): String {
    val sets = if (exercise.sets == 1) "1 set" else "${exercise.sets} sets"
    if (exercise.bestWeight <= 0.0) return sets
    val tenths = (exercise.bestWeight * 10).roundToInt()
    val best = if (tenths % 10 == 0) "${tenths / 10}" else "${tenths / 10}.${tenths % 10}"
    return "$sets · best $best kg"
}

/** "Mon, Dec 7 · 16 sets". */
fun workoutLine(workout: LoggedWorkout): String {
    val sets = if (workout.sets == 1) "1 set" else "${workout.sets} sets"
    return "${dayName(workout.date.dayOfWeek).take(3)}, ${shortDate(workout.date)} · $sets"
}

/** "1,520" kg or "16" sets, for the big number on the card. */
fun metricValue(volume: Double, sets: Int, metric: VolumeMetric): String = when (metric) {
    VolumeMetric.VOLUME -> formatThousands(volume)
    VolumeMetric.SETS -> sets.toString()
}

private fun shortDate(date: LocalDate): String = "${monthName(date.month.number).take(3)} ${date.day}"

private fun dayName(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "Monday"
    DayOfWeek.TUESDAY -> "Tuesday"
    DayOfWeek.WEDNESDAY -> "Wednesday"
    DayOfWeek.THURSDAY -> "Thursday"
    DayOfWeek.FRIDAY -> "Friday"
    DayOfWeek.SATURDAY -> "Saturday"
    DayOfWeek.SUNDAY -> "Sunday"
}

private fun monthName(number: Int): String = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)[number - 1]
