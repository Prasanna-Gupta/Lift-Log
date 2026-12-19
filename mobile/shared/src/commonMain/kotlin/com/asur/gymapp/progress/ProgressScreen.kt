package com.asur.gymapp.progress

import com.asur.gymapp.core.formatDayMonth
import com.asur.gymapp.core.formatThousands
import com.asur.gymapp.core.oneDecimal
import com.asur.gymapp.ui.AppColors
import com.asur.gymapp.ui.ErrorState
import com.asur.gymapp.ui.LoadingState
import com.asur.gymapp.ui.Radius
import com.asur.gymapp.ui.Spacing

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import kotlinx.datetime.isoDayNumber

@Composable
fun ProgressScreen(
    onBack: () -> Unit,
    // An initializer is required in common code; see NotificationsScreen.
    viewModel: ProgressViewModel = viewModel { ProgressViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val range = state.range
    val content = state.content

    // Once per visit. The flag is saveable, so it survives rotation (no
    // refetch) but starts false again the next time the screen is opened.
    var refreshedThisVisit by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!refreshedThisVisit) {
            refreshedThisVisit = true
            viewModel.onShown()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = Spacing.xs, end = Spacing.screen, top = Spacing.sm, bottom = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(22.dp))
            }
            Text("Progress", style = MaterialTheme.typography.titleLarge)
        }

        val s = when (content) {
            is ProgressContent.Loading -> {
                LoadingState()
                return@Column
            }
            is ProgressContent.Failed -> {
                // This used to be an uncaught fetch: offline, the app crashed.
                ErrorState(title = "Couldn't load your progress", message = content.message, onRetry = viewModel::load)
                return@Column
            }
            is ProgressContent.Loaded -> content.summary
        }

        val rangeVolume = when (range) {
            ProgressRange.WEEK -> s.volumeThisWeek
            ProgressRange.MONTH -> s.volumeThisMonth
            ProgressRange.ALL -> s.totalVolumeAllTime
        }
        val rangeWorkouts = when (range) {
            ProgressRange.WEEK -> s.workoutsThisWeek
            ProgressRange.MONTH -> s.workoutsThisMonth
            ProgressRange.ALL -> null
        }
        val deltaPercent = if (range == ProgressRange.WEEK && s.volumeLastWeek > 0.0) {
            ((s.volumeThisWeek - s.volumeLastWeek) / s.volumeLastWeek * 100).toInt()
        } else null
        val weights = remember(s, range) { weightsInRange(s, range) }
        val maxPr = s.prs.maxOfOrNull { it.weight }?.takeIf { it > 0 } ?: 1.0

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, top = Spacing.sm, bottom = Spacing.xxxl)
        ) {
            item(key = "range", contentType = "range") {
                RangeSwitch(selected = range, onSelect = viewModel::onRangeSelected)
                Spacer(Modifier.height(Spacing.md))
            }

            item(key = "volume", contentType = "card") {
                ProgressCard(modifier = Modifier.padding(bottom = Spacing.md)) {
                    CardHeadline(
                        label = when (range) {
                            ProgressRange.WEEK -> "VOLUME THIS WEEK"
                            ProgressRange.MONTH -> "VOLUME THIS MONTH"
                            ProgressRange.ALL -> "VOLUME ALL TIME"
                        },
                        aside = when (range) {
                            ProgressRange.WEEK -> "by day"
                            ProgressRange.MONTH -> "by week"
                            ProgressRange.ALL -> "by month"
                        },
                        value = formatThousands(rangeVolume),
                        unit = "kg",
                        chip = deltaPercent?.let { (if (it >= 0) "+" else "") + "$it% vs last week" }
                    )
                    val (bars, labels, highlight) = when (range) {
                        ProgressRange.WEEK -> {
                            // The summary's own day, not the clock's, so the bars
                            // can't disagree with the totals above them.
                            val week = weekChartBars(s)
                            Triple(week, week.map { dayInitial(it.first) }, s.today.dayOfWeek.isoDayNumber - 1)
                        }
                        ProgressRange.MONTH -> Triple(
                            s.weeklyVolumeThisMonth,
                            s.weeklyVolumeThisMonth.indices.map { "W${it + 1}" },
                            s.weeklyVolumeThisMonth.lastIndex
                        )
                        ProgressRange.ALL -> Triple(
                            s.monthlyVolumeAllTime,
                            s.monthlyVolumeAllTime.map { monthShort(it.first.month.number) },
                            s.monthlyVolumeAllTime.lastIndex
                        )
                    }
                    val empty = bars.all { it.second <= 0.0 }
                    Spacer(Modifier.height(Spacing.lg))
                    VolumeBarChart(bars = bars, labels = labels, highlightIndex = highlight, height = if (empty) 56.dp else 96.dp)
                    if (empty) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            when (range) {
                                ProgressRange.WEEK ->
                                    if (s.volumeLastWeek > 0) "No workouts yet this week. Last week you lifted ${formatThousands(s.volumeLastWeek)} kg."
                                    else "No workouts yet this week."
                                ProgressRange.MONTH -> "No workouts yet this month."
                                ProgressRange.ALL -> "Log a workout and your volume shows up here."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppColors.OnAccentContainer,
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(AppColors.AccentContainerDim)
                                .padding(Spacing.md)
                        )
                    }
                }
            }

            item(key = "stats", contentType = "stats") {
                Row(modifier = Modifier.padding(bottom = Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    StatTile(rangeWorkouts?.toString() ?: "${s.prs.size}", if (rangeWorkouts != null) "workouts" else "exercises", Modifier.weight(1f))
                    StatTile("${s.prsSetThisWeek}", "PRs this week", Modifier.weight(1f))
                    StatTile(s.prs.firstOrNull()?.let { "${trimKg(it.weight)} kg" } ?: "—", "best lift", Modifier.weight(1f))
                }
            }

            item(key = "weight", contentType = "card") {
                ProgressCard(modifier = Modifier.padding(bottom = Spacing.md)) {
                    val latest = s.weightHistory.lastOrNull()
                    CardHeadline(
                        label = "BODY WEIGHT",
                        // When the range has no weigh-ins, say how old the number is.
                        aside = if (latest != null && weights.isEmpty()) "last ${formatDayMonth(latest.first.toString())}" else null,
                        value = latest?.second?.oneDecimal() ?: "—",
                        unit = "kg",
                        chip = weightChangeLabel(weights, range)
                    )
                    Spacer(Modifier.height(Spacing.lg))
                    if (weights.size >= 2) {
                        WeightTrendChart(points = weights)
                    } else {
                        val shape = RoundedCornerShape(12.dp)
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .clip(shape)
                                .border(1.dp, AppColors.AccentContainer, shape)
                                .padding(Spacing.md),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                when {
                                    weights.isEmpty() -> when (range) {
                                        ProgressRange.WEEK -> "No weigh-ins this week."
                                        ProgressRange.MONTH -> "No weigh-ins this month."
                                        ProgressRange.ALL -> "No weigh-ins yet."
                                    }
                                    else -> "Only one weigh-in so far."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                "Log your weight on Profile to see a trend.",
                                style = MaterialTheme.typography.labelMedium,
                                color = AppColors.TextTertiary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            item(key = "pr-label", contentType = "label") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 2.dp, top = Spacing.sm, bottom = Spacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text("PERSONAL RECORDS", style = MaterialTheme.typography.labelSmall)
                    if (s.prs.isNotEmpty()) {
                        Text(if (s.prs.size == 1) "1 lift" else "${s.prs.size} lifts", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            if (s.prs.isEmpty()) {
                item(key = "pr-empty", contentType = "state") {
                    ProgressCard {
                        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.height(Spacing.sm))
                            Text("No records yet", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(Spacing.xs))
                            Text(
                                "Log a few weighted sets and your best lifts show up here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                // One grouped card: rows are clipped top/bottom by position.
                itemsIndexed(s.prs, contentType = { _, _ -> "pr" }) { index, pr ->
                    val top = if (index == 0) Radius.card else 0.dp
                    val bottom = if (index == s.prs.lastIndex) Radius.card else 0.dp
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom))
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        if (index > 0) HorizontalDivider(color = AppColors.Divider)
                        PrRow(pr = pr, isNew = isNewThisWeek(pr, s.today), fraction = (pr.weight / maxPr).toFloat())
                    }
                }
            }
        }
    }
}

@Composable
private fun RangeSwitch(selected: ProgressRange, onSelect: (ProgressRange) -> Unit) {
    val shape = RoundedCornerShape(Radius.control)
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, AppColors.Divider, shape)
            .padding(Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        ProgressRange.entries.forEach { r ->
            val active = r == selected
            Box(
                modifier = Modifier.weight(1f)
                    .heightIn(min = 34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) AppColors.AccentContainer else Color.Transparent)
                    .clickable { onSelect(r) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    r.label,
                    style = if (active) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
                    color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ProgressCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier.fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, AppColors.Divider, shape)
            .padding(Spacing.lg),
        content = content
    )
}

/** Small caps label, a big number with its unit, and an optional chip on the right. */
@Composable
private fun CardHeadline(label: String, aside: String?, value: String, unit: String, chip: String?) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
        aside?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = AppColors.TextTertiary) }
    }
    Spacer(Modifier.height(Spacing.xs))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(value, style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.width(6.dp))
        Text(unit, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        chip?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelMedium,
                color = AppColors.OnAccentContainer,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(Radius.chip))
                    .background(AppColors.AccentContainer)
                    .padding(horizontal = Spacing.sm, vertical = Spacing.xs)
            )
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(Radius.card)
    Column(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, AppColors.Divider, shape)
            .padding(Spacing.md)
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun VolumeBarChart(
    bars: List<Pair<LocalDate, Double>>,
    labels: List<String>,
    highlightIndex: Int,
    height: Dp,
) {
    if (bars.isEmpty()) return
    val maxVolume = bars.maxOf { it.second }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(height),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.Bottom
        ) {
            bars.forEachIndexed { i, (_, v) ->
                val target = when {
                    v <= 0.0 || maxVolume <= 0.0 -> 0f
                    else -> (v / maxVolume).toFloat()
                }
                val animated by animateFloatAsState(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 500),
                    label = "bar$i"
                )
                val highlighted = i == highlightIndex && v > 0.0
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Every column reserves the label's height, so all bars share
                    // one scale; only the highlighted bar shows its value.
                    Text(
                        if (highlighted) compactVolume(v) else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppColors.OnAccentContainer,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(Spacing.xs))
                    // Empty days keep a short stub so the axis still reads as a week.
                    val barModifier = if (v > 0.0) {
                        Modifier.fillMaxHeight(animated.coerceIn(0.1f, 1f))
                    } else {
                        Modifier.height(6.dp)
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth()
                            .then(barModifier)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when {
                                    v <= 0.0 -> AppColors.HeatEmpty
                                    highlighted -> MaterialTheme.colorScheme.primary
                                    else -> AppColors.HeatLow
                                }
                            )
                    )
                }
            }
        }
        Spacer(Modifier.height(Spacing.sm))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            labels.forEachIndexed { i, label ->
                val highlighted = i == highlightIndex
                Text(
                    label,
                    style = if (highlighted) MaterialTheme.typography.labelLarge.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize)
                    else MaterialTheme.typography.labelMedium,
                    color = if (highlighted) MaterialTheme.colorScheme.primary else AppColors.TextTertiary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PrRow(pr: ExercisePR, isNew: Boolean, fraction: Float) {
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0.04f, 1f),
        animationSpec = tween(durationMillis = 600),
        label = "prBar"
    )
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = Spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(AppColors.AccentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(Spacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        pr.exerciseName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isNew) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "NEW",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppColors.OnAccent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(
                    buildString {
                        append(if (pr.reps == 1) "1 rep" else "${pr.reps} reps")
                        pr.achievedOn?.let { append(" · ${formatDayMonth(it.toString())}") }
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Spacer(Modifier.width(Spacing.sm))
            Text(trimKg(pr.weight), style = MaterialTheme.typography.titleMedium, color = AppColors.OnAccentContainer)
            Spacer(Modifier.width(3.dp))
            Text("kg", style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(Spacing.sm))
        Box(
            modifier = Modifier.padding(start = 48.dp).fillMaxWidth().height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(AppColors.Divider)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(animated).fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(AppColors.HeatMid)
            )
        }
    }
}

/** "75" for whole kilos, "77.5" otherwise. */
private fun trimKg(kg: Double): String {
    val s = kg.oneDecimal()
    return if (s.endsWith(".0")) s.dropLast(2) else s
}

private fun dayInitial(date: LocalDate): String =
    listOf("M", "T", "W", "T", "F", "S", "S")[date.dayOfWeek.isoDayNumber - 1]

private fun monthShort(monthNumber: Int): String =
    listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")[monthNumber - 1]
