package com.asur.gymapp.diet

import com.asur.gymapp.core.DietLogRow
import com.asur.gymapp.core.NutritionTargets
import com.asur.gymapp.core.formatThousands
import com.asur.gymapp.core.headerDateLabel
import com.asur.gymapp.ui.AppColors
import com.asur.gymapp.ui.ErrorState
import com.asur.gymapp.ui.LoadingState
import com.asur.gymapp.ui.NavBarClearance
import com.asur.gymapp.ui.Radius
import com.asur.gymapp.ui.Spacing

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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
    // Recomputed when the day rolls over while the app stays open.
    val dateLabel = remember(state.date) { headerDateLabel() }

    // The whole page scrolls as one list, like Log workout, so the entries
    // never sit in a fixed box with empty space under them.
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, top = 6.dp, bottom = NavBarClearance)
    ) {
        item(key = "header", contentType = "header") {
            Column {
                Text(dateLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(Spacing.xs))
                Text("Fuel your day", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(Spacing.md))
                DietHeroCard(
                    totals = totals,
                    targets = state.targets,
                    caloriesBurned = state.caloriesBurned,
                )
                Spacer(Modifier.height(Spacing.md))
                LogFoodButton(onClick = { showFoodSearch = true })
                state.actionError?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(Spacing.xl))
            }
        }

        when {
            entriesState is DietEntriesState.Loading -> item(key = "loading", contentType = "state") { LoadingState() }
            entriesState is DietEntriesState.Failed -> item(key = "error", contentType = "state") {
                ErrorState(title = "Couldn't load today's entries", message = entriesState.message, onRetry = viewModel::retry)
            }
            entries.isEmpty() -> item(key = "empty", contentType = "state") { EmptyDietCard() }
            else -> {
                item(key = "entries-label", contentType = "label") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 2.dp, bottom = Spacing.sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text("TODAY'S ENTRIES", style = MaterialTheme.typography.labelSmall)
                        Text("${formatThousands(totals.calories.toDouble())} kcal", style = MaterialTheme.typography.bodySmall)
                    }
                }
                itemsIndexed(entries, key = { _, e -> e.id }, contentType = { _, _ -> "entry" }) { index, entry ->
                    val top = if (index == 0) Radius.card else 0.dp
                    val bottom = if (index == entries.lastIndex) Radius.card else 0.dp
                    Column {
                        SwipeToDeleteRow(
                            shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
                            onDelete = { entryPendingDelete = entry }
                        ) {
                            DietEntryRow(entry)
                        }
                        if (index < entries.lastIndex) {
                            HorizontalDivider(color = AppColors.Divider)
                        }
                    }
                }
                item(key = "swipe-hint", contentType = "label") {
                    Text(
                        "Swipe an entry left to delete it.",
                        style = MaterialTheme.typography.labelMedium,
                        color = AppColors.TextTertiary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = Spacing.md)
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
            text = {
                Text(
                    "${splitEntryLabel(entry.meal_label).first} will be removed from today. This can't be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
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

/** Calorie ring plus the three macro tiles. */
@Composable
private fun DietHeroCard(totals: DietTotals, targets: DietTargets?, caloriesBurned: Int) {
    val shape = RoundedCornerShape(20.dp)
    val t: NutritionTargets? = (targets as? DietTargets.Ready)?.targets
    // Burned calories are shown, not added to the budget: the target already
    // allows for the activity level chosen in onboarding.
    val calorieTarget = t?.targetCalories

    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, AppColors.Divider, shape)
            .padding(start = Spacing.lg, end = Spacing.lg, top = 18.dp, bottom = Spacing.lg)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CalorieRing(eaten = totals.calories, target = calorieTarget)
            Spacer(Modifier.width(18.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("EATEN", style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.height(2.dp))
                Text(
                    buildAnnotatedString {
                        append(formatThousands(totals.calories.toDouble()))
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = MaterialTheme.typography.bodyMedium.fontSize)) {
                            append(if (calorieTarget != null) " / ${formatThousands(calorieTarget.toDouble())} kcal" else " kcal")
                        }
                    },
                    style = MaterialTheme.typography.titleLarge
                )
                if (caloriesBurned > 0) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Burned $caloriesBurned kcal",
                        style = MaterialTheme.typography.labelMedium,
                        color = AppColors.OnAccentContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(Radius.chip))
                            .background(AppColors.AccentContainer)
                            .padding(horizontal = Spacing.sm, vertical = Spacing.xs)
                    )
                }
                (targets as? DietTargets.Unavailable)?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(it.message, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Spacer(Modifier.height(Spacing.lg))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            MacroTile("Protein", totals.proteinG, t?.targetProteinG, Modifier.weight(1f))
            MacroTile("Fat", totals.fatG, t?.targetFatG, Modifier.weight(1f))
            MacroTile("Fiber", totals.fiberG, t?.targetFiberG, Modifier.weight(1f))
        }
    }
}

/** A ring that fills as calories are eaten; the middle shows what's left. */
@Composable
private fun CalorieRing(eaten: Int, target: Int?) {
    val track = AppColors.Divider
    val fill = MaterialTheme.colorScheme.primary
    val fraction = if (target != null && target > 0) (eaten.toFloat() / target).coerceIn(0f, 1f) else 0f
    Box(modifier = Modifier.size(132.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 12.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(track, 0f, 360f, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke))
            if (eaten > 0 && fraction > 0f) {
                // A sliver of at least 3 degrees, so the first snack shows up.
                drawArc(
                    fill, -90f, (360f * fraction).coerceAtLeast(3f), useCenter = false,
                    topLeft = Offset(inset, inset), size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when {
                target == null -> {
                    Text(formatThousands(eaten.toDouble()), style = MaterialTheme.typography.headlineMedium.copy(color = MaterialTheme.colorScheme.onSurface))
                    Text("kcal eaten", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                eaten <= target -> {
                    Text(formatThousands((target - eaten).toDouble()), style = MaterialTheme.typography.headlineMedium.copy(color = MaterialTheme.colorScheme.onSurface))
                    Text("kcal left", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> {
                    Text(formatThousands((eaten - target).toDouble()), style = MaterialTheme.typography.headlineMedium.copy(color = MaterialTheme.colorScheme.onSurface))
                    Text("kcal over", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun MacroTile(label: String, current: Double, target: Int?, modifier: Modifier = Modifier) {
    val fraction = if (target != null && target > 0) (current / target).toFloat().coerceIn(0f, 1f) else 0f
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Radius.control))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(Spacing.md)
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(6.dp))
        Text(
            buildAnnotatedString {
                append("${current.roundToInt()}g")
                if (target != null) {
                    withStyle(SpanStyle(color = AppColors.TextTertiary, fontSize = MaterialTheme.typography.bodySmall.fontSize)) {
                        append(" / ${target}g")
                    }
                }
            },
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1
        )
        if (target != null) {
            Spacer(Modifier.height(Spacing.sm))
            Box(
                modifier = Modifier.fillMaxWidth().height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(AppColors.Divider)
            ) {
                if (current > 0) {
                    Box(
                        modifier = Modifier.fillMaxWidth(fraction.coerceAtLeast(0.04f)).fillMaxHeight()
                            .clip(RoundedCornerShape(3.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
    }
}

@Composable
private fun LogFoodButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(Radius.control))
            .background(MaterialTheme.colorScheme.primary)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = AppColors.OnAccent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Spacing.sm))
        Text("Log food", style = MaterialTheme.typography.labelLarge, color = AppColors.OnAccent)
    }
}

/** Dashed-looking empty card: invites the first entry without a big blank area. */
@Composable
private fun EmptyDietCard() {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(shape)
            .border(1.dp, AppColors.AccentContainer, shape)
            .padding(horizontal = Spacing.lg, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(CircleShape).background(AppColors.AccentContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Restaurant, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(Spacing.sm))
        Text("Nothing logged yet", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(Spacing.xs))
        Text(
            "Log your first meal and the ring fills up as you go.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DietEntryRow(entry: DietLogRow) {
    val (name, portion) = remember(entry.meal_label) { splitEntryLabel(entry.meal_label) }
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable { expanded = !expanded }
            .padding(horizontal = 14.dp, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(AppColors.AccentContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Restaurant, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(Spacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = if (expanded) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis
            )
            portion?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MacroChip("P ${entry.protein_g.roundToInt()}g")
                entry.fat_g?.let { MacroChip("F ${it.roundToInt()}g") }
                entry.fiber_g?.let { MacroChip("Fiber ${it.roundToInt()}g") }
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text("${entry.calories}", style = MaterialTheme.typography.titleSmall)
            Text("kcal", style = MaterialTheme.typography.labelMedium, color = AppColors.TextTertiary)
        }
    }
}

@Composable
private fun MacroChip(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = AppColors.OnAccentContainer,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(AppColors.AccentContainer)
            .padding(horizontal = Spacing.sm, vertical = 3.dp)
    )
}

/**
 * Drag the row left past a threshold to ask for a delete. The row springs back
 * either way; the confirm dialog does the actual delete. Built on plain drag
 * gestures so it doesn't depend on Material's swipe-to-dismiss API, which keeps
 * changing between versions.
 */
@Composable
private fun SwipeToDeleteRow(
    shape: Shape,
    onDelete: () -> Unit,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    val thresholdPx = with(LocalDensity.current) { 96.dp.toPx() }
    val maxDragPx = with(LocalDensity.current) { 140.dp.toPx() }
    val currentOnDelete by rememberUpdatedState(onDelete)

    Box(modifier = Modifier.fillMaxWidth().clip(shape)) {
        // What shows behind the row as it slides away.
        Row(
            modifier = Modifier.matchParentSize().background(AppColors.Destructive.copy(alpha = 0.18f)).padding(end = Spacing.xl),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Delete, contentDescription = null, tint = AppColors.Destructive, modifier = Modifier.size(20.dp))
        }
        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val passed = offsetX.value <= -thresholdPx
                            scope.launch { offsetX.animateTo(0f) }
                            if (passed) currentOnDelete()
                        },
                        onDragCancel = { scope.launch { offsetX.animateTo(0f) } },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            scope.launch { offsetX.snapTo((offsetX.value + dragAmount).coerceIn(-maxDragPx, 0f)) }
                        }
                    )
                }
        ) {
            content()
        }
    }
}
