package com.asur.gymapp.progress

import kotlinx.datetime.LocalDate
import kotlin.math.abs
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The body weight trend line and the labels around it. */
class WeightTrendTest {

    private fun day(month: Int, d: Int) = LocalDate(2026, month, d)
    private fun near(expected: Double, actual: Double) =
        assertTrue(abs(expected - actual) < 1e-9, "expected $expected, was $actual")

    @Test
    fun trendStartsAtTheFirstWeighIn() {
        val t = weightTrend(listOf(day(12, 1) to 70.0))
        assertEquals(1, t.size)
        near(70.0, t[0].trend)
    }

    @Test
    fun aNextDayWeighInPullsTheTrendAFifthOfTheWay() {
        val t = weightTrend(listOf(day(12, 1) to 70.0, day(12, 2) to 69.0))
        near(69.8, t[1].trend)
        near(69.0, t[1].weight)
    }

    @Test
    fun aLongGapPullsTheTrendFurther() {
        val nextDay = weightTrend(listOf(day(12, 1) to 70.0, day(12, 2) to 69.0))[1].trend
        val weekLater = weightTrend(listOf(day(12, 1) to 70.0, day(12, 8) to 69.0))[1].trend
        assertTrue(weekLater < nextDay)
        near(70.0 - (1 - 0.8.pow(7)), weekLater)
    }

    @Test
    fun oneSpikeBarelyMovesTheTrend() {
        val flat = (1..10).map { day(12, it) to 70.0 } + (day(12, 11) to 72.0)
        val last = weightTrend(flat).last()
        assertTrue(last.trend < 70.5, "trend ${last.trend}")
    }

    @Test
    fun rangeKeepsTheTrendFromEarlierWeighIns() {
        val history = listOf(day(11, 1) to 80.0, day(12, 15) to 78.0, day(12, 16) to 78.0)
        val s = emptySummaryFor(history, today = day(12, 17))
        val week = weightTrendInRange(s, ProgressRange.WEEK)
        assertEquals(listOf(day(12, 15), day(12, 16)), week.map { it.date })
        // Carried in from Nov 1, so well above the week's raw 78.0.
        assertTrue(week.first().trend > 78.0)
        assertEquals(emptyList(), weightTrendInRange(emptySummaryFor(emptyList(), day(12, 17)), ProgressRange.WEEK))
    }

    @Test
    fun summaryLine() {
        assertNull(weightTrendSummary(emptyList()))
        val short = listOf(
            WeightTrendPoint(day(12, 1), 70.0, 70.0),
            WeightTrendPoint(day(12, 3), 69.0, 69.84),
        )
        assertEquals("Trend 69.8 kg", weightTrendSummary(short))
        val down = listOf(
            WeightTrendPoint(day(11, 21), 67.0, 67.0),
            WeightTrendPoint(day(12, 21), 66.0, 66.1),
        )
        assertEquals("Trend 66.1 kg, down 0.2 kg a week", weightTrendSummary(down))
        val up = listOf(
            WeightTrendPoint(day(12, 1), 70.0, 70.0),
            WeightTrendPoint(day(12, 15), 71.0, 71.0),
        )
        assertEquals("Trend 71.0 kg, up 0.5 kg a week", weightTrendSummary(up))
        val flat = listOf(
            WeightTrendPoint(day(12, 1), 70.0, 70.0),
            WeightTrendPoint(day(12, 15), 70.1, 70.05),
        )
        assertEquals("Trend 70.1 kg, steady", weightTrendSummary(flat))
    }

    @Test
    fun axisTicks() {
        assertEquals(listOf(66.0, 66.5, 67.0), weightAxisTicks(66.1, 66.9))
        assertEquals(listOf(66.0, 66.5, 67.0, 67.5), weightAxisTicks(66.2, 67.1))
        assertEquals(listOf(66.0, 67.0, 68.0), weightAxisTicks(66.0, 68.0))
        assertEquals(listOf(64.0, 66.0, 68.0, 70.0), weightAxisTicks(65.8, 68.4))
        assertEquals(listOf(70.0, 70.5, 71.0), weightAxisTicks(70.0, 70.0))
        assertEquals(listOf(60.0, 65.0, 70.0), weightAxisTicks(61.0, 69.0))
    }

    @Test
    fun axisLabels() {
        assertEquals("66.5", axisLabel(66.5))
        assertEquals("67", axisLabel(67.0))
    }

    @Test
    fun axisDates() {
        assertEquals(
            listOf("Nov 22", "Dec 2", "Dec 11", "Dec 21"),
            weightAxisDates(day(11, 22), day(12, 21)).map { it.second }
        )
        assertEquals(listOf("Sep", "Oct", "Nov", "Dec"), weightAxisDates(day(8, 30), day(12, 21)).map { it.second })
        val long = weightAxisDates(LocalDate(2025, 1, 15), day(12, 21))
        assertTrue(long.size <= 5, "${long.size} labels")
        assertEquals(listOf("Dec 1"), weightAxisDates(day(12, 1), day(12, 1)).map { it.second })
    }

    private fun emptySummaryFor(history: List<Pair<LocalDate, Double>>, today: LocalDate) = ProgressSummary(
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
        weightHistory = history,
        today = today,
    )
}
