package com.asur.gymapp.feed

import com.asur.gymapp.core.supabase
import com.asur.gymapp.ui.AppColors
import com.asur.gymapp.ui.ErrorState
import com.asur.gymapp.ui.KzCard
import com.asur.gymapp.ui.KzIcons
import com.asur.gymapp.ui.LoadingState
import com.asur.gymapp.ui.MessageState
import com.asur.gymapp.ui.NavBarClearance
import com.asur.gymapp.ui.Radius
import com.asur.gymapp.ui.Spacing
import com.asur.gymapp.ui.DirectionsBike
import com.asur.gymapp.ui.DirectionsRun
import com.asur.gymapp.ui.Hiking
import com.asur.gymapp.ui.Pool
import com.asur.gymapp.ui.Rowing
import com.asur.gymapp.ui.SelfImprovement

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.jan.supabase.auth.auth
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** The icon for a band workout, by the type name the sync stores. */
fun cardioIconFor(activityType: String?): ImageVector = when (activityType) {
    "Running", "Treadmill" -> KzIcons.AutoMirrored.Filled.DirectionsRun
    "Walking" -> KzIcons.AutoMirrored.Filled.DirectionsWalk
    "Hiking" -> KzIcons.Filled.Hiking
    "Cycling", "Indoor cycling" -> KzIcons.AutoMirrored.Filled.DirectionsBike
    "Swimming" -> KzIcons.Filled.Pool
    "Rowing" -> KzIcons.Filled.Rowing
    "Yoga" -> KzIcons.Filled.SelfImprovement
    "Strength training" -> KzIcons.Filled.FitnessCenter
    else -> KzIcons.Filled.Favorite
}

@OptIn(ExperimentalTime::class)
@Composable
fun CardioDetailScreen(
    sessionId: String,
    onBack: () -> Unit,
    // An initializer is required in common code; see NotificationsScreen.
    viewModel: CardioDetailViewModel = viewModel { CardioDetailViewModel() },
) {
    val shown by viewModel.uiState.collectAsStateWithLifecycle()
    // Until show() runs, the ViewModel may still hold the last session opened.
    val state = if (shown.id == sessionId) shown.state else DetailState.Loading
    LaunchedEffect(sessionId) { viewModel.show(sessionId) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                KzIcons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                modifier = Modifier.size(22.dp).clickable(onClick = onBack)
            )
        }
        val detail = when (val current = state) {
            is DetailState.Loaded -> current.value
            is DetailState.Failed -> {
                ErrorState(title = "Couldn't load this workout", message = current.message, onRetry = viewModel::retry)
                return
            }
            is DetailState.NotFound -> {
                MessageState(title = "Couldn't load this workout", body = "It may have been removed, or its owner turned off Cardio sharing.")
                return
            }
            DetailState.Loading -> {
                LoadingState()
                return
            }
        }

        val session = detail.session
        val isOwn = session.user_id == supabase.auth.currentUserOrNull()?.id
        val ownerFirstName = detail.owner?.name?.trim()?.split(" ")?.firstOrNull()?.takeIf { it.isNotEmpty() }
        val title = cardioTitle(session)
        val subtitle = remember(session, isOwn, ownerFirstName) {
            buildList {
                if (!isOwn) add(ownerFirstName ?: "Someone")
                // "Evening ride" says less than "Cycling"; a plain "Treadmill" title needs no repeat.
                if (!title.equals(session.activity_type, ignoreCase = true)) add(session.activity_type)
                add(sessionTimeLabel(session))
            }.joinToString(" · ")
        }

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screen)
                .padding(bottom = NavBarClearance)
        ) {
            CardioHero(
                icon = cardioIconFor(session.activity_type),
                title = title,
                subtitle = subtitle,
                ownerInitial = if (isOwn) null else (detail.owner?.name?.take(1)?.uppercase() ?: "?"),
                ownerAvatarUrl = detail.owner?.avatar_url,
            )
            Spacer(Modifier.height(18.dp))
            DurationCard(session)
            heartRateSummary(session)?.let {
                Spacer(Modifier.height(Spacing.md))
                HeartRateCard(it)
            }
            sessionDate(session)?.let { date ->
                val monday = weekStartOf(date)
                val thisMonday = remember {
                    weekStartOf(Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date)
                }
                Spacer(Modifier.height(Spacing.md))
                WeekCard(
                    heading = weekHeading(ownerFirstName, isOwn, monday, thisMonday),
                    minutes = weekMinutes(detail.week, monday),
                    highlightDay = date.dayOfWeek.ordinal,
                    summary = weekSummary(detail.week.filter { s -> sessionDate(s)?.let { weekStartOf(it) == monday } == true }),
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(KzIcons.Filled.FavoriteBorder, contentDescription = null, tint = AppColors.TextTertiary, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (isOwn) "Synced from your band through Health Connect" else "Synced from ${ownerFirstName ?: "their"}'s band through Health Connect",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.TextTertiary
                )
            }
        }
    }
}

@Composable
private fun CardioHero(icon: ImageVector, title: String, subtitle: String, ownerInitial: String?, ownerAvatarUrl: String?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(56.dp)) {
            Box(
                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(AppColors.AccentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            }
            if (ownerInitial != null) {
                Box(
                    modifier = Modifier.align(Alignment.BottomEnd).size(26.dp).clip(CircleShape)
                        .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                        .padding(2.dp)
                ) {
                    Avatar(initial = ownerInitial, avatarUrl = ownerAvatarUrl, size = 22.dp)
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CardLabel(text: String, color: Color = AppColors.TextTertiary) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = color)
}

@Composable
private fun DurationCard(session: CardioSessionRow) {
    val (clock, unit) = formatClockDuration(sessionSeconds(session))
    val stats = cardioStats(session)
    KzCard {
        CardLabel("DURATION", color = AppColors.OnAccentContainer)
        Spacer(Modifier.height(Spacing.xs))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(clock, style = MaterialTheme.typography.displayMedium)
            Spacer(Modifier.width(6.dp))
            Text(
                unit,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        if (stats.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                stats.forEach { stat -> StatTile(stat, Modifier.weight(1f)) }
                // One or two tiles keep their size instead of stretching across.
                repeat(3 - stats.size.coerceAtMost(3)) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun StatTile(stat: CardioStat, modifier: Modifier) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(Radius.control))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(Spacing.md)
    ) {
        Text(
            buildAnnotatedString {
                append(stat.value)
                withStyle(
                    SpanStyle(
                        fontSize = MaterialTheme.typography.bodySmall.fontSize,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) { append(" ${stat.unit}") }
            },
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(stat.label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun HeartRateCard(hr: HeartRateSummary) {
    KzCard {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.weight(1f)) { CardLabel("HEART RATE") }
            Text(
                buildAnnotatedString {
                    append("max ")
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)) { append("${hr.max}") }
                    append(" bpm")
                },
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(Modifier.height(Spacing.xs))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${hr.avg}", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.width(6.dp))
            Text(
                "bpm average",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 5.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        // The low-to-high range on a 50-200 bpm bar, with a dot at the average.
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(14.dp)) {
            val lo = heartRateFraction(hr.min)
            val hi = heartRateFraction(hr.max)
            val avg = heartRateFraction(hr.avg)
            Box(
                modifier = Modifier.align(Alignment.CenterStart).fillMaxWidth().height(8.dp)
                    .clip(RoundedCornerShape(4.dp)).background(AppColors.Divider)
            )
            Box(
                modifier = Modifier.align(Alignment.CenterStart)
                    .offset(x = maxWidth * lo)
                    .width((maxWidth * (hi - lo)).coerceAtLeast(8.dp))
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Brush.horizontalGradient(listOf(AppColors.HeatMid, MaterialTheme.colorScheme.primary)))
            )
            Box(
                modifier = Modifier.align(Alignment.CenterStart)
                    .offset(x = (maxWidth * avg - 7.dp).coerceIn(0.dp, maxWidth - 14.dp))
                    .size(14.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface)
                    .border(3.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
        Spacer(Modifier.height(Spacing.sm))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("low ${hr.min}", style = MaterialTheme.typography.bodySmall, color = AppColors.TextTertiary)
            Text("avg ${hr.avg}", style = MaterialTheme.typography.bodySmall, color = AppColors.TextTertiary)
            Text("high ${hr.max}", style = MaterialTheme.typography.bodySmall, color = AppColors.TextTertiary)
        }
    }
}

private val weekLetters = listOf("M", "T", "W", "T", "F", "S", "S")

@Composable
private fun WeekCard(heading: String, minutes: List<Int>, highlightDay: Int, summary: String) {
    val most = (minutes.maxOrNull() ?: 0).coerceAtLeast(1)
    KzCard {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.weight(1f)) { CardLabel(heading) }
            Text("minutes", style = MaterialTheme.typography.bodySmall, color = AppColors.TextTertiary)
        }
        Spacer(Modifier.height(Spacing.md))
        Row(
            modifier = Modifier.fillMaxWidth().height(88.dp),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.Bottom
        ) {
            minutes.forEachIndexed { day, value ->
                val selected = day == highlightDay
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (selected) {
                        Text(
                            "$value",
                            style = MaterialTheme.typography.labelSmall,
                            color = AppColors.OnAccentContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(Spacing.xs))
                    }
                    val barHeight = if (value == 0) 6.dp else (72.dp * (value.toFloat() / most)).coerceAtLeast(6.dp)
                    Box(
                        modifier = Modifier.fillMaxWidth().height(barHeight)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when {
                                    selected -> MaterialTheme.colorScheme.primary
                                    value > 0 -> AppColors.AccentContainer
                                    else -> AppColors.HeatEmpty
                                }
                            )
                    )
                }
            }
        }
        Spacer(Modifier.height(Spacing.sm))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            weekLetters.forEachIndexed { day, letter ->
                val selected = day == highlightDay
                Text(
                    letter,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) MaterialTheme.colorScheme.primary else AppColors.TextTertiary,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = AppColors.Divider)
        Spacer(Modifier.height(Spacing.md))
        val count = summary.substringBefore(" · ")
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)) { append(count) }
                append(summary.removePrefix(count))
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
