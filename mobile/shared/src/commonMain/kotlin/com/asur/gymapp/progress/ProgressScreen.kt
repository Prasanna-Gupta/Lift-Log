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
import androidx.compose.material.icons.filled.Close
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
        val deltaPercent = if (range == ProgressRange.WEEK) {
            weekOverWeekPercent(s)
        } else null
        val weights = remember(s, range) { weightTrendInRange(s, range) }
        var metricName by rememberSaveable { mutableStateOf(VolumeMetric.VOLUME.name) }
        val metric = VolumeMetric.valueOf(metricName)
        // The tapped bar, by its first day; cleared when the range changes.
        var selectedStart by rememberSaveable(range) { mutableStateOf<String?>(null) }
        val bars = remember(s, range) { volumeBars(s, range) }
        val selectedIndex = bars.indexOfFirst { it.start.toString() == selectedStart }.takeIf { it >= 0 }
        val selectedBar = selectedIndex?.let { bars[it] }
        val breakdown = remember(s, selectedBar) { selectedBar?.let { volumeBreakdown(s, it) } }
        val rangeSets = when (range) {
            ProgressRange.ALL -> s.loggedWorkouts.sumOf { it.sets }
            else -> bars.sumOf { it.sets }
        }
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
                ProgressCard(
                    modifier = Modifier.padding(bottom = Spacing.md),
                    outlined = selectedBar != null,
                ) {
                    val unit = if (metric == VolumeMetric.VOLUME) "kg" else "sets"
                    if (selectedBar != null && breakdown != null) {
                        CardHeadline(
                            label = barHeadline(selectedBar, range),
                            labelColor = AppColors.OnAccentContainer,
                            trailing = { CloseChip(onClick = { selectedStart = null }) },
                            value = metricValue(selectedBar.volume, selectedBar.sets, metric),
                            unit = unit,
                            chip = barChip(breakdown, selectedIndex?.takeIf { it > 0 }?.let { bars[it - 1] }, range, metric)
                        )
                    } else {
                        CardHeadline(
                            label = when (range) {
                                ProgressRange.WEEK -> "${metric.label.uppercase()} THIS WEEK"
                                ProgressRange.MONTH -> "${metric.label.uppercase()} THIS MONTH"
                                ProgressRange.ALL -> "${metric.label.uppercase()} ALL TIME"
                            },
                            trailing = { MetricSwitch(selected = metric, onSelect = { metricName = it.name }) },
                            value = metricValue(rangeVolume, rangeSets, metric),
                            unit = unit,
                            chip = if (metric == VolumeMetric.VOLUME) {
                                deltaPercent?.let { (if (it >= 0) "+" else "") + "$it% vs last week" }
                            } else null
                        )
                    }
                    val labels = when (range) {
                        ProgressRange.WEEK -> bars.map { dayInitial(it.start) }
                        ProgressRange.MONTH -> bars.indices.map { "W${it + 1}" }
                        ProgressRange.ALL -> bars.map { monthShort(it.start.month.number) }
                    }
                    // The summary's own day, not the clock's, so the bars
                    // can't disagree with the totals above them.
                    val current = when (range) {
                        ProgressRange.WEEK -> s.today.dayOfWeek.isoDayNumber - 1
                        else -> bars.lastIndex
                    }
                    val empty = bars.all { it.value(metric) <= 0.0 }
                    Spacer(Modifier.height(Spacing.lg))
                    VolumeBarChart(
                        bars = bars.map { it.value(metric) },
                        labels = labels,
                        highlightIndex = selectedIndex ?: current,
                        selected = selectedIndex != null,
                        valueLabel = { barValueLabel(bars[it], metric) },
                        onBarTap = { i ->
                            val start = bars[i].start.toString()
                            selectedStart = if (selectedStart == start) null else start
                        },
                        height = if (empty) 56.dp else 96.dp
                    )
                    if (selectedBar != null && breakdown != null) {
                        Spacer(Modifier.height(Spacing.lg))
                        HorizontalDivider(color = AppColors.Divider)
                        Spacer(Modifier.height(Spacing.md))
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            val n = breakdown.workouts.size
                            Fact(n.toString(), if (n == 1) "workout" else "workouts", Modifier.weight(1f))
                            if (metric == VolumeMetric.VOLUME) {
                                Fact(selectedBar.sets.toString(), if (selectedBar.sets == 1) "set" else "sets", Modifier.weight(1f))
                            } else {
                                Fact(formatThousands(selectedBar.volume), "kg volume", Modifier.weight(1f))
                            }
                            val e = breakdown.exercises.size
                            Fact(e.toString(), if (e == 1) "exercise" else "exercises", Modifier.weight(1f))
                        }
                    } else if (empty) {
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
                    } else {
                        Spacer(Modifier.height(Spacing.sm))
                        Text(
                            when (range) {
                                ProgressRange.WEEK -> "Tap a day to see what you did."
                                ProgressRange.MONTH -> "Tap a week to see its workouts."
                                ProgressRange.ALL -> "Tap a month to see its workouts."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = AppColors.TextTertiary
                        )
                    }
                }
            }

            if (breakdown != null) {
                item(key = "breakdown", contentType = "card") {
                    ProgressCard(modifier = Modifier.padding(bottom = Spacing.md)) {
                        if (range == ProgressRange.WEEK) {
                            Text("EXERCISES THAT DAY", style = MaterialTheme.typography.labelSmall)
                            val top = breakdown.exercises.maxOfOrNull { it.volume }?.takeIf { it > 0 } ?: 1.0
                            breakdown.exercises.forEach { ex ->
                                BreakdownRow(ex.name, exerciseLine(ex), ex.volume, (ex.volume / top).toFloat())
                            }
                        } else {
                            Text(
                                if (range == ProgressRange.MONTH) "WORKOUTS THAT WEEK" else "WORKOUTS THAT MONTH",
                                style = MaterialTheme.typography.labelSmall
                            )
                            val shown = breakdown.workouts.take(8)
                            val top = shown.maxOfOrNull { it.volume }?.takeIf { it > 0 } ?: 1.0
                            shown.forEach { w ->
                                BreakdownRow(w.title ?: "Workout", workoutLine(w), w.volume, (w.volume / top).toFloat())
                            }
                            val more = breakdown.workouts.size - shown.size
                            if (more > 0) {
                                Spacer(Modifier.height(Spacing.sm))
                                Text("+$more more", style = MaterialTheme.typography.labelMedium, color = AppColors.TextTertiary)
                            }
                        }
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
                        aside = when {
                            latest == null -> null
                            // When the range has no weigh-ins, say how old the number is.
                            weights.isEmpty() -> "last ${formatDayMonth(latest.first.toString())}"
                            else -> when (range) {
                                ProgressRange.WEEK -> "last 7 days"
                                ProgressRange.MONTH -> "last 30 days"
                                ProgressRange.ALL -> if (weights.size == 1) "1 weigh-in" else "${weights.size} weigh-ins"
                            }
                        },
                        value = latest?.second?.oneDecimal() ?: "—",
                        unit = "kg",
                        // From the trend, so one heavy morning doesn't swing it.
                        chip = weightChangeLabel(weights.map { it.date to it.trend }, range)
                    )
                    weightTrendSummary(weights)?.let {
                        Spacer(Modifier.height(2.dp))
                        Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(Spacing.md))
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
private fun ProgressCard(
    modifier: Modifier = Modifier,
    // A violet edge while a bar is open, so the card reads as "showing one day".
    outlined: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier.fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, if (outlined) AppColors.HeatLow else AppColors.Divider, shape)
            .padding(Spacing.lg),
        content = content
    )
}

/** Small caps label, a big number with its unit, and an optional chip on the right. */
@Composable
private fun CardHeadline(
    label: String,
    value: String,
    unit: String,
    chip: String?,
    aside: String? = null,
    labelColor: Color = AppColors.TextTertiary,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = labelColor, modifier = Modifier.weight(1f))
        aside?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = AppColors.TextTertiary) }
        trailing?.invoke()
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
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = Spacing.sm)
                    .clip(RoundedCornerShape(Radius.chip))
                    .background(AppColors.AccentContainer)
                    .padding(horizontal = Spacing.sm, vertical = Spacing.xs)
            )
        }
    }
}

/** Volume / Sets switch in the volume card's corner. */
@Composable
private fun MetricSwitch(selected: VolumeMetric, onSelect: (VolumeMetric) -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .border(1.dp, AppColors.Divider, shape)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        VolumeMetric.entries.forEach { m ->
            val active = m == selected
            Text(
                m.label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) MaterialTheme.colorScheme.onSurface else AppColors.TextTertiary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) AppColors.AccentContainer else Color.Transparent)
                    .clickable { onSelect(m) }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}

/** "close ×" in the corner while a bar is open; tapping it goes back to the total. */
@Composable
private fun CloseChip(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("close", style = MaterialTheme.typography.labelMedium, color = AppColors.TextTertiary)
        Spacer(Modifier.width(4.dp))
        Icon(Icons.Filled.Close, contentDescription = "Close", tint = AppColors.TextTertiary, modifier = Modifier.size(14.dp))
    }
}

/** A small number over its label, in the row under the bars. */
@Composable
private fun Fact(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 1)
    }
}

/** One exercise or workout in the breakdown card: name, detail line, volume and a bar. */
@Composable
private fun BreakdownRow(name: String, detail: String, volume: Double, fraction: Float) {
    HorizontalDivider(color = AppColors.Divider, modifier = Modifier.padding(top = Spacing.sm))
    Column(modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(Spacing.sm))
            Text(formatThousands(volume), style = MaterialTheme.typography.titleSmall, color = AppColors.OnAccentContainer)
            Spacer(Modifier.width(4.dp))
            Text("kg", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(detail, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            Spacer(Modifier.width(Spacing.sm))
            Box(
                modifier = Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(AppColors.Divider)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(fraction.coerceIn(0.04f, 1f)).fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp)).background(AppColors.HeatMid)
                )
            }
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
    bars: List<Double>,
    labels: List<String>,
    highlightIndex: Int,
    /** True while a bar is open: the others dim and the open one shows its value. */
    selected: Boolean,
    valueLabel: (Int) -> String,
    onBarTap: (Int) -> Unit,
    height: Dp,
) {
    if (bars.isEmpty()) return
    val maxValue = bars.max()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(height),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.Bottom
        ) {
            bars.forEachIndexed { i, v ->
                val target = when {
                    v <= 0.0 || maxValue <= 0.0 -> 0f
                    else -> (v / maxValue).toFloat()
                }
                val animated by animateFloatAsState(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 500),
                    label = "bar$i"
                )
                val highlighted = i == highlightIndex && v > 0.0
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight()
                        // The whole column is the tap target, not just the bar.
                        .then(if (v > 0.0) Modifier.clickable { onBarTap(i) } else Modifier),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Every column reserves the label's height, so all bars share
                    // one scale; only the highlighted bar shows its value.
                    Text(
                        if (highlighted) valueLabel(i) else "",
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
                    val shape = RoundedCornerShape(6.dp)
                    Box(
                        modifier = Modifier.fillMaxWidth()
                            .then(barModifier)
                            .clip(shape)
                            .background(
                                when {
                                    v <= 0.0 -> AppColors.HeatEmpty
                                    highlighted -> MaterialTheme.colorScheme.primary
                                    selected -> AppColors.AccentContainer
                                    else -> AppColors.HeatLow
                                }
                            )
                            .then(
                                if (highlighted && selected) Modifier.border(2.dp, AppColors.OnAccentContainer.copy(alpha = 0.35f), shape)
                                else Modifier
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
