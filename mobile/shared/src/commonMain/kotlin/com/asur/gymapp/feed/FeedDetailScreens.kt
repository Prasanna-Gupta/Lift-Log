package com.asur.gymapp.feed

import com.asur.gymapp.core.formatDayMonth
import com.asur.gymapp.core.oneDecimal
import com.asur.gymapp.core.supabase
import com.asur.gymapp.ui.AppColors
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.jan.supabase.auth.auth

@Composable
fun WorkoutDetailScreen(
    workoutId: String,
    onBack: () -> Unit,
    // An initializer is required in common code; see NotificationsScreen.
    viewModel: WorkoutDetailViewModel = viewModel { WorkoutDetailViewModel() },
) {
    val shown by viewModel.uiState.collectAsStateWithLifecycle()
    // Until show() runs, the ViewModel may still hold the last workout opened.
    val state = if (shown.id == workoutId) shown.state else DetailState.Loading
    LaunchedEffect(workoutId) { viewModel.show(workoutId) }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                modifier = Modifier.size(22.dp).clickable(onClick = onBack)
            )
        }
        val detail = when (val current = state) {
            is DetailState.Loaded -> current.value
            else -> {
                DetailPlaceholder(current, notFoundText = "Couldn't load this workout", onRetry = viewModel::retry)
                return
            }
        }
        val workout = detail.header
        val owner = detail.owner
        val isOwnWorkout = workout.user_id == supabase.auth.currentUserOrNull()?.id
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isOwnWorkout && owner?.avatar_url != null) {
                AsyncImage(
                    model = owner.avatar_url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(36.dp).clip(CircleShape)
                )
                Spacer(Modifier.width(10.dp))
            }
            Column {
                Text(
                    workout.title ?: "Workout",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                    fontWeight = FontWeight.Medium
                )
                Text(
                    if (isOwnWorkout) formatDayMonth(workout.date) else "${owner?.name ?: "Someone"} · ${formatDayMonth(workout.date)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.TextTertiary
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 120.dp)
        ) {
            items(detail.exercises, key = { it.exerciseId }) { exercise ->
                val exerciseName = exercise.name
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp)
                ) {
                    Text(exerciseName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                        Spacer(Modifier.width(26.dp))
                        Text("KG", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.5.sp))
                        Text("REPS", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.5.sp))
                    }
                    exercise.sets.forEach { set ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                            Box(
                                modifier = Modifier.size(26.dp).clip(RoundedCornerShape(7.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${set.set_number}", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp), fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("${set.weight ?: 0.0}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Text("${set.reps ?: 0}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DietDetailScreen(
    dietLogId: String,
    onBack: () -> Unit,
    viewModel: DietDetailViewModel = viewModel { DietDetailViewModel() },
) {
    val shown by viewModel.uiState.collectAsStateWithLifecycle()
    val state = if (shown.id == dietLogId) shown.state else DetailState.Loading
    LaunchedEffect(dietLogId) { viewModel.show(dietLogId) }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                modifier = Modifier.size(22.dp).clickable(onClick = onBack)
            )
        }
        val (log, owner) = when (val current = state) {
            is DetailState.Loaded -> current.value
            else -> {
                DetailPlaceholder(current, notFoundText = "Couldn't load this entry", onRetry = viewModel::retry)
                return
            }
        }
        val isOwnLog = log.user_id == supabase.auth.currentUserOrNull()?.id
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!isOwnLog && owner?.avatar_url != null) {
                    AsyncImage(
                        model = owner.avatar_url,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(36.dp).clip(CircleShape)
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Column {
                    Text(
                        log.meal_label ?: "Entry",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        if (isOwnLog) formatDayMonth(log.date) else "${owner?.name ?: "Someone"} · ${formatDayMonth(log.date)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.TextTertiary
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            Column(
                modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(18.dp)
            ) {
                MacroRow("Calories", "${log.calories}")
                MacroRow("Protein", "${log.protein_g.oneDecimal()} g")
                log.fat_g?.let { MacroRow("Fat", "${it.oneDecimal()} g") }
                log.fiber_g?.let { MacroRow("Fiber", "${it.oneDecimal()} g", showDivider = false) }
            }
        }
    }
}

/** The spinner, not-found message or error with a retry, for either detail screen. */
@Composable
private fun DetailPlaceholder(state: DetailState<*>, notFoundText: String, onRetry: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
        when (state) {
            is DetailState.Failed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(notFoundText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Text(state.message, style = MaterialTheme.typography.bodySmall, color = AppColors.TextTertiary)
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onRetry) { Text("Try again", color = MaterialTheme.colorScheme.primary) }
            }
            is DetailState.NotFound ->
                Text(notFoundText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun MacroRow(label: String, value: String, showDivider: Boolean = true) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
    if (showDivider) HorizontalDivider(color = AppColors.Divider)
}
