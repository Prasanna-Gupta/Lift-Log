package com.asur.gymapp.progress

import com.asur.gymapp.core.formatDayMonth
import com.asur.gymapp.core.oneDecimal
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt

/** One weigh-in and the smoothed trend weight on that day. */
data class WeightTrendPoint(val date: LocalDate, val weight: Double, val trend: Double)

/** How much of the gap between the trend and a new weigh-in is closed per day. */
private const val DAILY_SMOOTHING = 0.2

/**
 * Smoothed trend weight for each weigh-in: an exponential moving average where
 * recent weigh-ins count most. It works per day, not per weigh-in, so a reading
 * after a week's gap moves the trend further than one from the next morning.
 * [history] must be sorted by date, one weigh-in per day.
 */
fun weightTrend(history: List<Pair<LocalDate, Double>>): List<WeightTrendPoint> {
    val out = ArrayList<WeightTrendPoint>(history.size)
    var trend = 0.0
    var previous: LocalDate? = null
    for ((date, weight) in history) {
        trend = when (val prev = previous) {
            null -> weight
            else -> {
                val days = prev.daysUntil(date).coerceAtLeast(1)
                val pull = 1 - (1 - DAILY_SMOOTHING).pow(days)
                trend + pull * (weight - trend)
            }
        }
        previous = date
        out += WeightTrendPoint(date, weight, trend)
    }
    return out
}

/**
 * Trend points inside the selected range. The trend is worked out over the
 * whole history first, so the Week line starts where the earlier weigh-ins
 * left it instead of at the week's first reading.
 */
fun weightTrendInRange(summary: ProgressSummary, range: ProgressRange): List<WeightTrendPoint> {
    val inRange = weightsInRange(summary, range)
    if (inRange.isEmpty()) return emptyList()
    val first = inRange.first().first
    return weightTrend(summary.weightHistory).filter { it.date >= first }
}

/**
 * The line under the body weight number: "Trend 66.3 kg, down 0.2 kg a week".
 * Says "steady" under 0.1 kg a week, and leaves the rate out when the points
 * span less than a week, since a rate from two days of data means little.
 */
fun weightTrendSummary(points: List<WeightTrendPoint>): String? {
    if (points.size < 2) return null
    val now = "Trend ${points.last().trend.oneDecimal()} kg"
    val days = points.first().date.daysUntil(points.last().date)
    if (days < 7) return now
    val perWeek = (points.last().trend - points.first().trend) / days * 7
    val tenths = (abs(perWeek) * 10).roundToInt()
    if (tenths == 0) return "$now, steady"
    val direction = if (perWeek < 0) "down" else "up"
    return "$now, $direction ${tenths / 10}.${tenths % 10} kg a week"
}

/**
 * Evenly spaced gridline values that cover [low]..[high]: three or four lines,
 * on half-kilo steps for a small spread, then 1, 2, 5 and 10 kg steps.
 */
fun weightAxisTicks(low: Double, high: Double): List<Double> {
    val step = listOf(0.5, 1.0, 2.0, 5.0, 10.0).firstOrNull { step ->
        (ceil(high / step) - floor(low / step)).roundToInt() <= 3
    } ?: (ceil((high - low) / 3 / 10) * 10).coerceAtLeast(10.0)
    val bottom = floor(low / step).roundToInt()
    val top = maxOf(ceil(high / step).roundToInt(), bottom + 2)
    return (bottom..top).map { it * step }
}

/** Gridline label: "66.5", "67", "70". */
fun axisLabel(value: Double): String {
    val tenths = (value * 10).roundToInt()
    return if (tenths % 10 == 0) "${tenths / 10}" else "${tenths / 10}.${abs(tenths % 10)}"
}

/**
 * Dates to label under the chart. Up to two months: four evenly spaced days
 * ("Nov 22"). Longer: the first of each month ("Sep"), thinned to at most five.
 */
fun weightAxisDates(first: LocalDate, last: LocalDate): List<Pair<LocalDate, String>> {
    val span = first.daysUntil(last)
    if (span <= 60) {
        if (span == 0) return listOf(first to formatDayMonth(first.toString()))
        return (0..3).map { i ->
            val day = first.plus(DatePeriod(days = (span * i / 3.0).roundToInt()))
            day to formatDayMonth(day.toString())
        }.distinctBy { it.first }
    }
    val months = mutableListOf<LocalDate>()
    var month = LocalDate(first.year, first.month, 1).plus(DatePeriod(months = 1))
    while (month <= last) {
        months += month
        month = month.plus(DatePeriod(months = 1))
    }
    val every = (months.size + 4) / 5
    return months.filterIndexed { i, _ -> i % every == 0 }.map { it to shortMonth(it.month.number) }
}

private fun shortMonth(number: Int): String =
    listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")[number - 1]
