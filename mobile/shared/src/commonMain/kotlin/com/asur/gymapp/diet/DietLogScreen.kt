package com.asur.gymapp.diet

import com.asur.gymapp.core.DietLogRow
import com.asur.gymapp.core.formatDayMonth
import com.asur.gymapp.ui.AppColors

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun DietLogScreen(
    onNestedChange: (Boolean) -> Unit = {},
    // An initializer is required in common code; see NotificationsScreen.
    viewModel: DietLogViewModel = viewModel { DietLogViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Saveable, so rotating while searching stays on the search screen.
    var showFoodSearch by rememberSaveable { mutableStateOf(false) }
    var entryPendingDelete by remember { mutableStateOf<DietLogRow?>(null) }

    LaunchedEffect(showFoodSearch) { onNestedChange(showFoodSearch) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResumed() }

    if (showFoodSearch) {
        FoodSearchScreen(
            onFoodSelected = { entry ->
                viewModel.onFoodSelected(entry)
                showFoodSearch = false
            },
            onBack = { showFoodSearch = false }
        )
        return
    }

    val entriesState = state.entries
    val entries = state.loadedEntries
    val totals = state.totals
    val caloriesBurned = state.caloriesBurned

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(4.dp))
        Text(
            "Today, ${formatDayMonth(state.date)}",
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(3.dp))
        Text(
            when {
                entriesState !is DietEntriesState.Loaded -> ""
                entries.isEmpty() -> "Nothing logged yet"
                entries.size == 1 -> "1 entry logged"
                else -> "${entries.size} entries logged"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                val t = (state.targets as? DietTargets.Ready)?.targets
                if (t != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Today's progress", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        if (caloriesBurned > 0) {
                            Text(
                                "+$caloriesBurned cal burned",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    NutrientRow("Calories", totals.calories.toDouble(), (t.targetCalories + caloriesBurned).toDouble(), "")
                    Spacer(Modifier.height(14.dp))
                    NutrientRow("Protein", totals.proteinG, t.targetProteinG.toDouble(), "g")
                    Spacer(Modifier.height(14.dp))
                    NutrientRow("Fat", totals.fatG, t.targetFatG.toDouble(), "g")
                    Spacer(Modifier.height(14.dp))
                    NutrientRow("Fiber", totals.fiberG, t.targetFiberG.toDouble(), "g")
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${totals.calories}", style = MaterialTheme.typography.displayLarge.copy(fontSize = 32.sp), fontWeight = FontWeight.Medium)
                            Text("calories today", style = MaterialTheme.typography.bodySmall, color = AppColors.TextTertiary)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${totals.proteinG.toInt()}g", style = MaterialTheme.typography.displayLarge.copy(fontSize = 32.sp), fontWeight = FontWeight.Medium)
                            Text("protein today", style = MaterialTheme.typography.bodySmall, color = AppColors.TextTertiary)
                        }
                    }
                    (state.targets as? DietTargets.Unavailable)?.let {
                        Spacer(Modifier.height(10.dp))
                        Text(it.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surface)
                .clickable { showFoodSearch = true }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(34.dp).clip(CircleShape).background(AppColors.AccentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text("Search food", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }

        state.actionError?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Spacer(Modifier.height(22.dp))

        if (entries.isNotEmpty()) {
            Text("TODAY'S ENTRIES", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
        }

        Box(modifier = Modifier.weight(1f)) {
            if (entriesState is DietEntriesState.Loading) {
                Box(modifier = Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.TopCenter) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else if (entriesState is DietEntriesState.Failed) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Couldn't load today's entries", style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp), fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        entriesState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = viewModel::retry) { Text("Try again", color = MaterialTheme.colorScheme.primary) }
                }
            } else if (entries.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(bottom = 120.dp)
                ) {
                    itemsIndexed(entries, key = { _, e -> e.id }) { index, entry ->
                        var expanded by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 13.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).clickable { expanded = !expanded }
                            ) {
                                Text(
                                    entry.meal_label ?: "Entry",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = if (expanded) Int.MAX_VALUE else 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    buildString {
                                        append("${entry.calories} cal · ${entry.protein_g.toInt()}g protein")
                                        entry.fat_g?.let { append(" · ${it.toInt()}g fat") }
                                        entry.fiber_g?.let { append(" · ${it.toInt()}g fiber") }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.TextTertiary
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Delete entry",
                                tint = AppColors.TextTertiary,
                                modifier = Modifier.size(16.dp).clickable { entryPendingDelete = entry }
                            )
                        }
                        if (index < entries.lastIndex) HorizontalDivider(color = AppColors.Divider)
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Restaurant, contentDescription = null, tint = AppColors.TextTertiary, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("Nothing logged yet", style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp), fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Search for a food to start tracking today.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    entryPendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { entryPendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.medium,
            title = { Text("Delete this entry?", style = MaterialTheme.typography.titleMedium) },
            text = { Text("This can't be undone.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
            confirmButton = {
                TextButton(onClick = {
                    entryPendingDelete = null
                    viewModel.onDeleteConfirmed(entry)
                }) { Text("Delete", color = AppColors.Destructive) }
            },
            dismissButton = {
                TextButton(onClick = { entryPendingDelete = null }) { Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        )
    }
}

@Composable
private fun NutrientRow(label: String, current: Double, target: Double, unit: String) {
    val fraction = if (target > 0) (current / target).toFloat().coerceIn(0f, 1f) else 0f
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "${current.toInt()}$unit / ${target.toInt()}$unit",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }
        Spacer(Modifier.height(7.dp))
        Box(
            modifier = Modifier.fillMaxWidth().height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(AppColors.Divider)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(fraction.coerceAtLeast(if (current > 0) 0.02f else 0f)).fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}
