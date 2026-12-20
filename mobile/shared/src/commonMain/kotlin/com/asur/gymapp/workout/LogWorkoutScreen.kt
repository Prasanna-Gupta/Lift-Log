package com.asur.gymapp.workout

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.foundation.Image
import com.asur.gymapp.ui.rememberMuscleIconPainters
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.ExperimentalFoundationApi
import com.asur.gymapp.ui.Spacing
import com.asur.gymapp.ui.SectionLabel
import com.asur.gymapp.ui.Radius
import com.asur.gymapp.ui.PrimaryButton
import com.asur.gymapp.ui.MessageState
import com.asur.gymapp.ui.LoadingState
import com.asur.gymapp.ui.KzCard
import com.asur.gymapp.core.headerDateLabel
import com.asur.gymapp.core.formatThousands
import com.asur.gymapp.core.Exercise
import com.asur.gymapp.core.WorkoutRow
import com.asur.gymapp.core.formatDayMonth
import com.asur.gymapp.core.supabase
import com.asur.gymapp.ui.AppColors
import com.asur.gymapp.ui.MuscleGroupIcon
import com.asur.gymapp.ui.NavBarClearance
import com.asur.gymapp.ui.OverflowChipRow

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlinx.datetime.DayOfWeek
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject

private val MILESTONES = setOf(7, 14, 30, 50, 100, 200, 365)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogWorkoutScreen(
    onNestedChange: (Boolean) -> Unit = {},
    // An initializer is required in common code; see NotificationsScreen.
    viewModel: LogWorkoutViewModel = viewModel { LogWorkoutViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val drafts = state.drafts

    LaunchedEffect(state.screen) {
        onNestedChange(state.screen !is LogScreen.Summary)
    }

    when (val screen = state.screen) {
        is LogScreen.Picker -> {
            val draft = state.draft(screen.draftId)
            if (draft == null) {
                // The draft is gone (removed elsewhere): nothing to show here.
                LaunchedEffect(screen) { viewModel.backToSummary() }
                return
            }
            ExercisePickerScreen(
                exercises = state.exercises,
                alreadySelected = draft.blocks.map { it.exercise.id }.toSet(),
                onSelect = { exercise -> viewModel.addExercise(screen.draftId, exercise) },
                onBack = { viewModel.backToBuilder(screen.draftId) }
            )
        }
        is LogScreen.Builder -> {
            val draft = state.draft(screen.draftId)
            if (draft == null) {
                // The draft is gone (removed elsewhere): nothing to show here.
                LaunchedEffect(screen) { viewModel.backToSummary() }
                return
            }
            WorkoutBuilderScreen(
                title = draft.title,
                onTitleChange = { newTitle -> viewModel.updateDraft(screen.draftId) { it.copy(title = newTitle) } },
                blocks = draft.blocks,
                onBlocksChange = { newBlocks -> viewModel.updateDraft(screen.draftId) { it.copy(blocks = newBlocks) } },
                onAddExercise = { viewModel.openPicker(screen.draftId) },
                onBack = viewModel::backToSummary,
                saving = state.saving,
                alreadySaved = state.isSaved(draft),
                statusMessage = state.statusMessage,
                onSave = { viewModel.onSave(screen.draftId) }
            )
        }
        is LogScreen.Summary -> {
            val lastLoggedDates = state.lastLoggedDates
            val todayStatus = state.todayStatus
            val loadError = state.exercisesError

            // Once per visit to the summary: returning from a save refreshes
            // it, rotating doesn't.
            var refreshedThisVisit by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                if (!refreshedThisVisit) {
                    refreshedThisVisit = true
                    viewModel.refreshSummary()
                }
            }

            val dateLabel = remember { headerDateLabel() }
            // Most recent logged template, for "Last workout: Upper, Oct 5".
            val lastWorkout = remember(lastLoggedDates) { lastLoggedDates.maxByOrNull { it.value } }

            // The whole page scrolls as one list, so the header never clips the
            // first card and the last item clears the floating nav bar.
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, top = 6.dp, bottom = NavBarClearance)
            ) {
                item(key = "header") {
                    Column {
                        Text(dateLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(Spacing.xs))
                        Text("Ready to train?", style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.height(Spacing.md))
                        TodayHeroCard(
                            loggedToday = todayStatus.hasLoggedToday,
                            exerciseCount = todayStatus.exerciseCount,
                            lastWorkout = lastWorkout?.let { "${it.key}, ${formatDayMonth(it.value)}" },
                            onStart = viewModel::openNewDay
                        )
                        loadError?.let {
                            Spacer(Modifier.height(Spacing.md))
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = viewModel::loadExercises) { Text("Try again", color = MaterialTheme.colorScheme.primary) }
                        }
                        Spacer(Modifier.height(Spacing.md))
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("YOUR TEMPLATES", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f).padding(start = 2.dp))
                            Text(
                                if (drafts.size == 1) "1 saved" else "${drafts.size} saved",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                items(drafts, key = { it.id }) { draft ->
                    DayCard(
                        draft = draft,
                        lastLoggedDate = lastLoggedDates[draft.title],
                        showRemove = drafts.size > 1,
                        onOpen = { viewModel.openDraft(draft.id) },
                        onRemove = { viewModel.removeDraft(draft.id) }
                    )
                }
            }
            val templatesState = state.templates
            if (templatesState != null) {
                val loaded = templatesState as? TemplatesState.Loaded
                val templates = loaded?.templates.orEmpty()
                val templateCounts = loaded?.exerciseCounts.orEmpty()
                val loadingTemplates = templatesState is TemplatesState.Loading || state.addingFromTemplate

                ModalBottomSheet(
                    onDismissRequest = viewModel::closeNewDay,
                    containerColor = MaterialTheme.colorScheme.surface,
                    dragHandle = { Box(
                        modifier = Modifier.padding(top = 10.dp).width(36.dp).height(4.dp)
                            .clip(RoundedCornerShape(2.dp)).background(AppColors.Divider)
                    ) }
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screen).padding(top = Spacing.md, bottom = Spacing.xxxl)) {
                        Text("Start a workout", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(Spacing.xs))
                        Text(
                            "Begin from scratch or reuse a template.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(Spacing.lg))

                        Row(
                            modifier = Modifier.fillMaxWidth().height(56.dp)
                                .clip(RoundedCornerShape(Radius.card))
                                .dashedOutline(MaterialTheme.colorScheme.outline, Radius.card)
                                .clickable(onClick = viewModel::addBlankDay),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(Spacing.sm))
                            Text("Blank workout", style = MaterialTheme.typography.labelLarge)
                        }

                        if (templatesState is TemplatesState.Failed) {
                            Spacer(Modifier.height(Spacing.lg))
                            Text(templatesState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        if (loadingTemplates) {
                            LoadingState()
                        } else if (templates.isNotEmpty()) {
                            Spacer(Modifier.height(Spacing.xl))
                            SectionLabel("From a template")
                            Column(
                                modifier = Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(Radius.card))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(1.dp, AppColors.Divider, RoundedCornerShape(Radius.card))
                            ) {
                                templates.forEach { template ->
                                    val count = templateCounts[template.id] ?: 0
                                    Row(
                                        modifier = Modifier.fillMaxWidth()
                                            .clickable { viewModel.addFromTemplate(template) }
                                            .padding(horizontal = 14.dp, vertical = Spacing.md),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconTile(Icons.Filled.FitnessCenter, size = 36.dp)
                                        Spacer(Modifier.width(Spacing.md))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(template.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(if (count == 1) "1 exercise" else "$count exercises", style = MaterialTheme.typography.bodySmall)
                                        }
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = AppColors.TextTertiary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** "Ready to train?" card: today's status and the one button that starts a workout. */
@Composable
private fun TodayHeroCard(loggedToday: Boolean, exerciseCount: Int, lastWorkout: String?, onStart: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(shape)
            .background(AppColors.AccentContainerDim)
            .border(1.dp, AppColors.AccentContainer, shape)
            .padding(Spacing.lg)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (loggedToday) Icons.Filled.Check else Icons.Filled.FitnessCenter,
                    contentDescription = null,
                    tint = AppColors.OnAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(Spacing.md))
            Column {
                Text(
                    if (loggedToday) (if (exerciseCount == 1) "1 exercise logged today" else "$exerciseCount exercises logged today")
                    else "Nothing logged today",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    when {
                        loggedToday -> "Nice work. Add another session if you trained twice."
                        lastWorkout != null -> "Last workout: $lastWorkout"
                        else -> "Your first workout starts here."
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        PrimaryButton(
            text = if (loggedToday) "Start another workout" else "Start a workout",
            onClick = onStart
        )
    }
}

/** Accent-tinted rounded square holding an icon, used at the start of rows. */
@Composable
private fun IconTile(icon: ImageVector, size: Dp = 40.dp) {
    Box(
        modifier = Modifier.size(size).clip(RoundedCornerShape(12.dp)).background(AppColors.AccentContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(size * 0.45f))
    }
}

/** Muscle drawing in an accent-tinted rounded square. */
@Composable
private fun MuscleTile(muscleGroup: String?, size: Dp = 40.dp) {
    Box(
        modifier = Modifier.size(size).clip(RoundedCornerShape(12.dp)).background(AppColors.AccentContainer),
        contentAlignment = Alignment.Center
    ) {
        MuscleGroupIcon(muscleGroup = muscleGroup, modifier = Modifier.size(size * 0.86f))
    }
}

/** A dashed rounded outline. */
private fun Modifier.dashedOutline(color: Color, cornerRadius: Dp): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
        cornerRadius = CornerRadius(cornerRadius.toPx())
    )
}

/** "⋯" button that opens a small menu with one destructive action. */
@Composable
private fun OverflowMenu(actionLabel: String, onAction: () -> Unit, contentDescription: String = "More options") {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.offset(x = 12.dp, y = (-10).dp)) {
            Icon(Icons.Filled.MoreHoriz, contentDescription = contentDescription, tint = AppColors.TextTertiary)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ) {
            DropdownMenuItem(
                text = { Text(actionLabel, color = AppColors.Destructive) },
                onClick = { open = false; onAction() }
            )
        }
    }
}

@Composable
private fun DayCard(
    draft: WorkoutDraft,
    lastLoggedDate: String?,
    showRemove: Boolean,
    onOpen: () -> Unit,
    onRemove: () -> Unit
) {
    val muscleGroups = remember(draft.blocks) {
        draft.blocks.mapNotNull { it.exercise.muscle_group }.distinct()
    }
    val count = draft.blocks.size
    val subtitle = when {
        count == 0 -> "No exercises yet"
        lastLoggedDate != null -> "${if (count == 1) "1 exercise" else "$count exercises"} · last done ${formatDayMonth(lastLoggedDate)}"
        else -> "${if (count == 1) "1 exercise" else "$count exercises"} · never logged"
    }

    KzCard(onClick = onOpen, contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.Top) {
            IconTile(Icons.Filled.FitnessCenter)
            Spacer(Modifier.width(Spacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(draft.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(3.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
            }
            if (showRemove) {
                OverflowMenu(actionLabel = "Delete template", onAction = onRemove, contentDescription = "Options for ${draft.title}")
            }
        }
        if (muscleGroups.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.md))
            OverflowChipRow(
                items = muscleGroups,
                spacing = 6.dp,
                chip = { group -> MuscleTag(group) },
                overflowChip = { hidden -> MuscleTag("+$hidden", dim = true) }
            )
        }
    }
}

@Composable
private fun MuscleTag(text: String, dim: Boolean = false) {
    Box(
        modifier = Modifier.clip(RoundedCornerShape(6.dp))
            .background(if (dim) AppColors.AccentContainerDim else AppColors.AccentContainer)
            .padding(horizontal = Spacing.sm, vertical = 3.dp)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
            color = if (dim) AppColors.TextTertiary else AppColors.OnAccentContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkoutBuilderScreen(
    title: String,
    onTitleChange: (String) -> Unit,
    blocks: List<ExerciseBlock>,
    onBlocksChange: (List<ExerciseBlock>) -> Unit,
    onAddExercise: () -> Unit,
    onBack: () -> Unit,
    saving: Boolean,
    alreadySaved: Boolean,
    statusMessage: String?,
    onSave: () -> Unit
) {
    val totalSets = blocks.sumOf { it.sets.size }
    val filled = remember(blocks) { setsToSave(blocks) }
    val volume = filled.sumOf { it.weight * it.reps }

    // imePadding keeps the bottom bar above the keyboard while typing sets.
    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = Spacing.xs, end = Spacing.screen, top = Spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                BasicTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Tap the name to rename", style = MaterialTheme.typography.bodySmall)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screen, vertical = Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            StatTile(value = "${blocks.size}", label = if (blocks.size == 1) "exercise" else "exercises", modifier = Modifier.weight(1f))
            StatTile(value = "${filled.size} / $totalSets", label = "sets filled", modifier = Modifier.weight(1f))
            StatTile(value = formatThousands(volume), label = "kg volume", accent = true, modifier = Modifier.weight(1f))
        }

        statusMessage?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = Spacing.screen, end = Spacing.screen, bottom = Spacing.sm)
            )
        }

        if (blocks.isEmpty()) {
            Box(modifier = Modifier.weight(1f)) {
                MessageState(
                    title = "No exercises yet",
                    body = "Add your first exercise to start logging sets.",
                    icon = Icons.Filled.FitnessCenter
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, bottom = Spacing.lg)
            ) {
                items(blocks, key = { it.exercise.id }) { block ->
                    ExerciseTableCard(
                        block = block,
                        onChanged = { updated ->
                            onBlocksChange(blocks.map { if (it.exercise.id == block.exercise.id) updated else it })
                        },
                        onRemove = {
                            onBlocksChange(blocks.filter { it.exercise.id != block.exercise.id })
                        }
                    )
                }
            }
        }

        // Bottom bar: always within thumb reach.
        HorizontalDivider(color = AppColors.Divider)
        Row(
            modifier = Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .navigationBarsPadding()
                .padding(horizontal = Spacing.screen, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val outline = RoundedCornerShape(Radius.control)
            Row(
                modifier = Modifier.weight(1f).height(52.dp).clip(outline)
                    .border(1.dp, MaterialTheme.colorScheme.outline, outline)
                    .clickable(onClick = onAddExercise),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Exercise", style = MaterialTheme.typography.labelLarge)
            }
            Box(modifier = Modifier.weight(1.4f)) {
                PrimaryButton(
                    text = if (alreadySaved) "Saved" else "Save workout",
                    onClick = onSave,
                    enabled = blocks.isNotEmpty() && !alreadySaved,
                    loading = saving
                )
            }
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier, accent: Boolean = false) {
    val shape = RoundedCornerShape(Radius.control)
    Column(
        modifier = modifier.clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, AppColors.Divider, shape)
            .padding(horizontal = Spacing.md, vertical = 10.dp)
    ) {
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            color = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 1)
    }
}

private val SetColumnWidth = 36.dp
private val RemoveColumnWidth = 36.dp

@Composable
private fun ExerciseTableCard(block: ExerciseBlock, onChanged: (ExerciseBlock) -> Unit, onRemove: () -> Unit) {
    var confirmDelete by remember { mutableStateOf(false) }
    val details = listOfNotNull(
        block.exercise.muscle_group?.replaceFirstChar { it.uppercase() },
        block.exercise.equipment_type?.replaceFirstChar { it.uppercase() }
    ).joinToString(" · ")

    KzCard(contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MuscleTile(block.exercise.muscle_group)
            Spacer(Modifier.width(Spacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(block.exercise.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (details.isNotEmpty()) Text(details, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
            OverflowMenu(actionLabel = "Remove exercise", onAction = { confirmDelete = true }, contentDescription = "Options for ${block.exercise.name}")
        }

        Spacer(Modifier.height(Spacing.md))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text("SET", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(SetColumnWidth))
            Text("KG", style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Text("REPS", style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(RemoveColumnWidth))
        }

        block.sets.forEachIndexed { index, set ->
            Spacer(Modifier.height(Spacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.width(SetColumnWidth)) {
                    Box(
                        modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(AppColors.Divider),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${index + 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                SetField(
                    value = set.weight,
                    onValueChange = { v ->
                        val updated = block.sets.toMutableList()
                        updated[index] = set.copy(weight = v)
                        onChanged(block.copy(sets = updated))
                    },
                    modifier = Modifier.weight(1f)
                )
                SetField(
                    value = set.reps,
                    onValueChange = { v ->
                        val updated = block.sets.toMutableList()
                        updated[index] = set.copy(reps = v)
                        onChanged(block.copy(sets = updated))
                    },
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier.size(RemoveColumnWidth).clip(CircleShape).clickable {
                        val updated = block.sets.toMutableList()
                        updated.removeAt(index)
                        if (updated.isEmpty()) updated.add(SetEntry())
                        onChanged(block.copy(sets = updated))
                    },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove set ${index + 1}", tint = AppColors.TextTertiary, modifier = Modifier.size(16.dp))
                }
            }
        }

        Spacer(Modifier.height(Spacing.xs))
        TextButton(
            onClick = { onChanged(block.copy(sets = (block.sets + SetEntry()).toMutableList())) },
            contentPadding = PaddingValues(horizontal = Spacing.sm),
            modifier = Modifier.offset(x = (-8).dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(Spacing.xs))
            Text("Add set", style = MaterialTheme.typography.labelLarge.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize), color = MaterialTheme.colorScheme.primary)
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.medium,
            title = { Text("Remove ${block.exercise.name}?", style = MaterialTheme.typography.titleMedium) },
            text = { Text("This clears any sets you've logged for it in this card.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onRemove() }) { Text("Remove", color = AppColors.Destructive) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        )
    }
}

@Composable
private fun SetField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    BasicTextField(
        value = value,
        onValueChange = { raw -> onValueChange(raw.filter { it.isDigit() || it == '.' }.take(6)) },
        singleLine = true,
        textStyle = MaterialTheme.typography.titleSmall.copy(color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
        decorationBox = { inner ->
            Box(
                modifier = Modifier.fillMaxWidth().height(40.dp).clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, if (value.isNotEmpty()) AppColors.AccentContainer else AppColors.Divider, shape)
                    .padding(horizontal = Spacing.sm),
                contentAlignment = Alignment.Center
            ) {
                if (value.isEmpty()) {
                    Text("–", style = MaterialTheme.typography.titleSmall, color = AppColors.TextTertiary)
                }
                inner()
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun ExercisePickerScreen(
    exercises: List<Exercise>,
    alreadySelected: Set<String>,
    onSelect: (Exercise) -> Unit,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var muscleFilter by remember { mutableStateOf<String?>(null) }
    var equipmentFilter by remember { mutableStateOf<String?>(null) }
    var showMuscleSheet by remember { mutableStateOf(false) }
    var showEquipmentSheet by remember { mutableStateOf(false) }

    val muscles = remember(exercises) { exercises.mapNotNull { it.muscle_group }.distinct().sorted() }
    val equipmentOptions = remember(exercises) { exercises.mapNotNull { it.equipment_type }.distinct().sorted() }
    val filtered = remember(query, muscleFilter, equipmentFilter, exercises) {
        exercises.filter { ex ->
            (query.isBlank() || ex.name.contains(query, ignoreCase = true)) &&
                    (muscleFilter == null || ex.muscle_group == muscleFilter) &&
                    (equipmentFilter == null || ex.equipment_type == equipmentFilter)
        }
    }
    val musclePainter = rememberMuscleIconPainters()
    val rowTitleStyle = MaterialTheme.typography.titleSmall.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize)
    // A, B, C… sections; digits and symbols go under "#".
    val sections = remember(filtered) {
        filtered.groupBy { ex -> ex.name.firstOrNull()?.uppercaseChar()?.takeIf { it.isLetter() } ?: '#' }
            .entries.sortedBy { if (it.key == '#') ' ' else it.key }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = Spacing.xs, end = Spacing.screen, top = Spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("Add exercise", style = MaterialTheme.typography.titleLarge)
        }

        val fieldShape = RoundedCornerShape(Radius.control)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screen, vertical = Spacing.sm)
                .height(48.dp)
                .clip(fieldShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, if (query.isNotEmpty()) AppColors.AccentContainer else AppColors.Divider, fieldShape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = AppColors.TextTertiary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text("Search ${exercises.size} exercises", style = MaterialTheme.typography.bodyMedium, color = AppColors.TextTertiary)
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }, modifier = Modifier.offset(x = 10.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = AppColors.TextTertiary, modifier = Modifier.size(16.dp))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screen, vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            PickerFilterChip(
                placeholder = "Muscle group",
                value = muscleFilter?.replaceFirstChar { it.uppercase() },
                onOpen = { showMuscleSheet = true },
                onClear = { muscleFilter = null }
            )
            PickerFilterChip(
                placeholder = "Equipment",
                value = equipmentFilter?.replaceFirstChar { it.uppercase() },
                onOpen = { showEquipmentSheet = true },
                onClear = { equipmentFilter = null }
            )
        }

        if (filtered.isEmpty()) {
            MessageState(
                title = "No matches",
                body = "Try a different search or clear a filter.",
                icon = Icons.Filled.SearchOff
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, top = Spacing.sm, bottom = Spacing.xxl)
            ) {
                item(key = "count", contentType = "count") {
                    Text(
                        if (filtered.size == 1) "1 RESULT" else "${filtered.size} RESULTS",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(start = 2.dp, bottom = Spacing.xs)
                    )
                }
                sections.forEach { (letter, group) ->
                    stickyHeader(key = "h-$letter", contentType = "header") {
                        Text(
                            letter.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth()
                                .background(MaterialTheme.colorScheme.background)
                                .padding(start = 2.dp, top = Spacing.md, bottom = 6.dp)
                        )
                    }
                    itemsIndexed(group, key = { _, e -> e.id }, contentType = { _, _ -> "exercise" }) { index, exercise ->
                        PickerRow(
                            exercise = exercise,
                            painter = musclePainter(exercise.muscle_group),
                            titleStyle = rowTitleStyle,
                            added = exercise.id in alreadySelected,
                            first = index == 0,
                            last = index == group.lastIndex,
                            onSelect = { onSelect(exercise) }
                        )
                    }
                }
            }
        }
    }

    if (showMuscleSheet) {
        FilterSheet(
            title = "Muscle group",
            options = muscles,
            selected = muscleFilter,
            onSelect = { muscleFilter = it; showMuscleSheet = false },
            onDismiss = { showMuscleSheet = false }
        )
    }
    if (showEquipmentSheet) {
        FilterSheet(
            title = "Equipment",
            options = equipmentOptions,
            selected = equipmentFilter,
            onSelect = { equipmentFilter = it; showEquipmentSheet = false },
            onDismiss = { showEquipmentSheet = false }
        )
    }
}

/** One exercise in the picker. Rows of a letter section join into one card. */
@Composable
private fun PickerRow(
    exercise: Exercise,
    painter: Painter,
    titleStyle: TextStyle,
    added: Boolean,
    first: Boolean,
    last: Boolean,
    onSelect: () -> Unit,
) {
    val r = Radius.card
    val shape = RoundedCornerShape(
        topStart = if (first) r else 0.dp, topEnd = if (first) r else 0.dp,
        bottomStart = if (last) r else 0.dp, bottomEnd = if (last) r else 0.dp
    )
    val details = listOfNotNull(
        exercise.muscle_group?.replaceFirstChar { it.uppercase() },
        exercise.equipment_type?.replaceFirstChar { it.uppercase() }
    ).joinToString(" · ")
    Column(modifier = Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surface)) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .clickable(enabled = !added, onClick = onSelect)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(AppColors.AccentContainer),
                contentAlignment = Alignment.Center
            ) {
                Image(painter = painter, contentDescription = null, modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.width(Spacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(exercise.name, style = titleStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (details.isNotEmpty()) Text(details, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
            Spacer(Modifier.width(Spacing.sm))
            if (added) {
                Row(
                    modifier = Modifier.height(32.dp).clip(RoundedCornerShape(16.dp))
                        .background(AppColors.AccentContainer)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Added", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            } else {
                Box(
                    modifier = Modifier.size(32.dp).clip(CircleShape).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add ${exercise.name}", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
            }
        }
        if (!last) HorizontalDivider(color = AppColors.Divider, modifier = Modifier.padding(start = 66.dp))
    }
}

/** "Muscle group ▾" until a value is picked, then "Chest ×" (tap × to clear). */
@Composable
private fun PickerFilterChip(placeholder: String, value: String?, onOpen: () -> Unit, onClear: () -> Unit) {
    val active = value != null
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier.height(36.dp).clip(shape)
            .background(if (active) AppColors.Accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (active) AppColors.Accent.copy(alpha = 0.5f) else AppColors.Divider, shape)
            .clickable(onClick = onOpen)
            .padding(start = 14.dp, end = if (active) 4.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            value ?: placeholder,
            style = if (active) MaterialTheme.typography.labelLarge.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize) else MaterialTheme.typography.bodyMedium,
            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (active) {
            Box(
                modifier = Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onClear),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Clear $placeholder filter", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
            }
        } else {
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(
    title: String,
    options: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { Box(
            modifier = Modifier.padding(top = 10.dp).width(36.dp).height(4.dp)
                .clip(RoundedCornerShape(2.dp)).background(AppColors.Divider)
        ) }
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(14.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterOptionChip(label = "All", active = selected == null, onClick = { onSelect(null) })
                options.forEach { option ->
                    FilterOptionChip(
                        label = option.replaceFirstChar { it.uppercase() },
                        active = selected == option,
                        onClick = { onSelect(option) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterOptionChip(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

data class SaveResult(val newStreak: Int, val wasComeback: Boolean)

/** The workout is saved first and atomically; refreshing the reusable template is a second, best-effort step. */
data class SaveWorkoutResult(val workoutId: String, val templateUpdated: Boolean)

/**
 * Saves the workout on [logDate]. With [replacingWorkoutId] (the workout this
 * draft already logged that day) it updates that one in place, title included,
 * instead of adding another (supabase/migrations/0007).
 */
suspend fun saveWorkout(
    title: String,
    blocks: List<ExerciseBlock>,
    logDate: String,
    replacingWorkoutId: String?,
): SaveWorkoutResult {
    val setsJson = buildJsonArray {
        setsToSave(blocks).forEach { set ->
            addJsonObject {
                put("exercise_id", set.exerciseId)
                put("set_number", set.setNumber)
                put("weight", set.weight)
                put("reps", set.reps)
            }
        }
    }

    val workout = supabase.postgrest.rpc(
        "update_workout_with_sets",
        buildJsonObject {
            put("p_workout_id", replacingWorkoutId)
            put("p_title", title)
            put("p_date", logDate)
            put("p_sets", setsJson)
        }
    ).decodeAs<WorkoutRow>()

    if (blocks.isEmpty()) return SaveWorkoutResult(workout.id, templateUpdated = true)

    // One atomic RPC (supabase/migrations/0002): the template can never be left half-written.
    val templateUpdated = try {
        supabase.postgrest.rpc(
            "save_workout_template",
            buildJsonObject {
                put("p_name", title)
                put("p_exercise_ids", buildJsonArray { blocks.forEach { add(JsonPrimitive(it.exercise.id)) } })
            }
        )
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }
    return SaveWorkoutResult(workout.id, templateUpdated)
}
