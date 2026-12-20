package com.asur.gymapp.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import com.asur.gymapp.core.formatDayMonth
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt

enum class ProgressRange(val label: String) {
    WEEK("Week"), MONTH("Month"), ALL("All time")
}

sealed interface ProgressContent {
    data object Loading : ProgressContent

    data class Failed(val message: String) : ProgressContent

    data class Loaded(val summary: ProgressSummary) : ProgressContent
}

data class ProgressUiState(
    val content: ProgressContent = ProgressContent.Loading,
    val range: ProgressRange = ProgressRange.WEEK,
)

/**
 * Holds the progress summary across rotation. Building it reads every logged
 * workout and all of their sets, which the screen used to redo on each turn of
 * the phone.
 *
 * Workouts are logged on another screen, so [onShown] refreshes on every visit.
 * The previous summary stays on screen while it does, instead of a spinner.
 */
class ProgressViewModel(
    private val fetch: suspend () -> ProgressSummary = { fetchProgressSummary() },
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProgressUiState())
    val uiState: StateFlow<ProgressUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    fun onShown() {
        if (loadJob?.isActive == true) return
        load()
    }

    fun load() {
        loadJob?.cancel()
        // Keep showing the last summary during a refresh.
        if (_uiState.value.content !is ProgressContent.Loaded) {
            _uiState.update { it.copy(content = ProgressContent.Loading) }
        }
        loadJob = viewModelScope.launch {
            try {
                val summary = fetch()
                _uiState.update { it.copy(content = ProgressContent.Loaded(summary)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    // A failed background refresh leaves the old numbers up.
                    if (state.content is ProgressContent.Loaded) state
                    else state.copy(content = ProgressContent.Failed(e.message ?: "Couldn't load your progress"))
                }
            }
        }
    }

    fun onRangeSelected(range: ProgressRange) {
        _uiState.update { it.copy(range = range) }
    }
}

/** Monday to Sunday of the summary's week, with zero for days without volume. */
fun weekChartBars(summary: ProgressSummary): List<Pair<LocalDate, Double>> {
    val monday = startOfWeek(summary.today)
    return (0..6).map { offset ->
        val day = monday.plus(DatePeriod(days = offset))
        day to (summary.dailyVolumeLast7[day] ?: 0.0)
    }
}

/** Weigh-ins inside the selected range, counted back from the summary's day. */
fun weightsInRange(summary: ProgressSummary, range: ProgressRange): List<Pair<LocalDate, Double>> {
    val cutoff = when (range) {
        ProgressRange.WEEK -> summary.today.minus(DatePeriod(days = 6))
        ProgressRange.MONTH -> summary.today.minus(DatePeriod(days = 29))
        ProgressRange.ALL -> return summary.weightHistory
    }
    return summary.weightHistory.filter { it.first >= cutoff }
}

/**
 * "vs last week" on the volume card: this week so far against last week up to
 * the same weekday. Comparing against all of last week made every Monday read
 * as a big drop. Null when last week had nothing by this point to compare with.
 */
fun weekOverWeekPercent(summary: ProgressSummary): Int? {
    val before = summary.volumeLastWeekToDate
    if (before <= 0.0) return null
    return ((summary.volumeThisWeek - before) / before * 100).roundToInt()
}

/**
 * The chip on the body weight card: "−0.6 kg in 7 days", "+0.4 kg in 30 days",
 * "−0.9 kg since Sep 14". The Week and Month ranges count back 7 and 30 days
 * from today, so the chip says that rather than "this week". Null with fewer
 * than two weigh-ins, since there's no change to show.
 */
fun weightChangeLabel(points: List<Pair<LocalDate, Double>>, range: ProgressRange): String? {
    if (points.size < 2) return null
    val tenths = ((points.last().second - points.first().second) * 10).roundToInt()
    val period = when (range) {
        ProgressRange.WEEK -> "in 7 days"
        ProgressRange.MONTH -> "in 30 days"
        ProgressRange.ALL -> "since ${formatDayMonth(points.first().first.toString())}"
    }
    if (tenths == 0) return "No change $period"
    val sign = if (tenths > 0) "+" else "−"
    val abs = kotlin.math.abs(tenths)
    return "$sign${abs / 10}.${abs % 10} kg $period"
}

/** True when the record was set in the summary's current week, for the NEW badge. */
fun isNewThisWeek(pr: ExercisePR, today: LocalDate): Boolean =
    pr.achievedOn?.let { it >= startOfWeek(today) && it <= today } ?: false

/** Short volume for the label over a bar: "850", "1.5k", "21k". */
fun compactVolume(kg: Double): String {
    val n = kg.roundToInt()
    return when {
        n < 1000 -> n.toString()
        n < 10_000 -> {
            val tenths = (n + 50) / 100
            if (tenths % 10 == 0) "${tenths / 10}k" else "${tenths / 10}.${tenths % 10}k"
        }
        else -> "${(n + 500) / 1000}k"
    }
}
