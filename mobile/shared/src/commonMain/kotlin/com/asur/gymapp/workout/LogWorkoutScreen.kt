package com.asur.gymapp.workout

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

            // The whole page scrolls as one list, so the header never clips the
            // first card and the last item clears the floating nav bar.
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = NavBarClearance)
            ) {
                item(key = "header") {
                    Column {
                        Text(
                            "Today, ${formatDayMonth(state.today)}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (todayStatus.hasLoggedToday) "${todayStatus.exerciseCount} exercises logged"
                            else "Nothing logged yet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(16.dp))

                        loadError?.let {
                            Text(it, color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = viewModel::loadExercises) { Text("Try again", color = MaterialTheme.colorScheme.primary) }
                            Spacer(Modifier.height(10.dp))
                        }

                        Text(
                            "YOUR TEMPLATES",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(start = 2.dp)
                        )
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
                item(key = "new-day") {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, AppColors.Divider, RoundedCornerShape(16.dp))
                            .clickable(onClick = viewModel::openNewDay)
                            .heightIn(min = 52.dp)
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("New day", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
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
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                        Spacer(Modifier.height(4.dp))
                        Text("New day", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "Start blank or reuse a template",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable(onClick = viewModel::addBlankDay)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(34.dp).clip(CircleShape)
                                    .background(AppColors.AccentContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Text("Blank workout", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        }

                        if (templatesState is TemplatesState.Failed) {
                            Spacer(Modifier.height(16.dp))
                            Text(templatesState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        if (loadingTemplates) {
                            Spacer(Modifier.height(20.dp))
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.height(20.dp))
                        } else if (templates.isNotEmpty()) {
                            Spacer(Modifier.height(20.dp))
                            Text(
                                "FROM A TEMPLATE",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(start = 2.dp, bottom = 8.dp)
                            )
                            Column(
                                modifier = Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, AppColors.Divider, RoundedCornerShape(14.dp))
                            ) {
                                templates.forEachIndexed { index, template ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth()
                                            .clickable { viewModel.addFromTemplate(template) }
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(template.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            Spacer(Modifier.height(2.dp))
                                            val count = templateCounts[template.id] ?: 0
                                            Text(
                                                if (count == 1) "1 exercise" else "$count exercises",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AppColors.TextTertiary
                                            )
                                        }
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = AppColors.TextTertiary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (index < templates.lastIndex) HorizontalDivider(color = AppColors.Divider)
                                }
                            }
                        }

                        Spacer(Modifier.height(20.dp))
                        Box(
                            modifier = Modifier.fillMaxWidth().clickable(onClick = viewModel::closeNewDay).padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Cancel", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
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

    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onOpen)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(draft.title, style = MaterialTheme.typography.titleSmall)
                if (muscleGroups.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    OverflowChipRow(
                        items = muscleGroups,
                        spacing = 5.dp,
                        chip = { group ->
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(5.dp))
                                    .background(AppColors.AccentContainer)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    group,
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        overflowChip = { hidden ->
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(5.dp))
                                    .background(AppColors.AccentContainerDim)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    "+$hidden",
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                    color = AppColors.TextTertiary,
                                    maxLines = 1
                                )
                            }
                        }
                    )
                }
            }
            if (showRemove) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Remove day",
                    tint = AppColors.TextTertiary,
                    // 40dp tap area around a 16dp glyph, pulled into the card's corner.
                    modifier = Modifier.offset(x = 12.dp, y = (-12).dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onRemove)
                        .padding(12.dp)
                )
            } else {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = AppColors.TextTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        Text(
            when {
                draft.blocks.isEmpty() -> "No exercises yet"
                lastLoggedDate != null -> "last done ${formatDayMonth(lastLoggedDate)}"
                else -> "never logged"
            },
            style = MaterialTheme.typography.bodySmall,
            color = AppColors.TextTertiary
        )

        if (draft.blocks.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            OverflowChipRow(
                items = draft.blocks,
                modifier = Modifier.fillMaxWidth(),
                chip = { block ->
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            block.exercise.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                overflowChip = { hidden ->
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                            .border(1.dp, AppColors.Divider, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            "+$hidden",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            )
        }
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
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                modifier = Modifier.size(22.dp).clickable(onClick = onBack)
            )
            Spacer(Modifier.width(14.dp))

            BasicTextField(
                value = title,
                onValueChange = onTitleChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.weight(1f)
            )

            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier.clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable(enabled = blocks.isNotEmpty() && !saving && !alreadySaved, onClick = onSave)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    when {
                        saving -> "Saving"
                        alreadySaved -> "Saved"
                        else -> "Save"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = if (blocks.isNotEmpty() && !saving && !alreadySaved) MaterialTheme.colorScheme.primary else AppColors.TextTertiary
                )
            }
        }

        statusMessage?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp)
            )
        }

        Spacer(Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier.weight(1f).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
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
            item {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, AppColors.Divider, RoundedCornerShape(16.dp))
                        .clickable(onClick = onAddExercise)
                        .padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add exercise", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ExerciseTableCard(block: ExerciseBlock, onChanged: (ExerciseBlock) -> Unit, onRemove: () -> Unit) {
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
            Box(
                modifier = Modifier.size(34.dp).clip(CircleShape).background(AppColors.AccentContainer),
                contentAlignment = Alignment.Center
            ) {
                MuscleGroupIcon(muscleGroup = block.exercise.muscle_group, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(
                block.exercise.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                Icons.Outlined.Delete,
                contentDescription = "Remove exercise",
                tint = AppColors.TextTertiary,
                modifier = Modifier.size(16.dp).clickable { confirmDelete = true }
            )
        }

        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
            Spacer(Modifier.width(26.dp))
            Text("KG", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.5.sp))
            Text("REPS", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.5.sp))
            Spacer(Modifier.width(26.dp))
        }

        block.sets.forEachIndexed { index, set ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                Box(
                    modifier = Modifier.size(26.dp).clip(RoundedCornerShape(7.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text("${index + 1}", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp), fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.width(8.dp))
                SetField(
                    value = set.weight,
                    onValueChange = { v ->
                        val updated = block.sets.toMutableList()
                        updated[index] = set.copy(weight = v)
                        onChanged(block.copy(sets = updated))
                    },
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                SetField(
                    value = set.reps,
                    onValueChange = { v ->
                        val updated = block.sets.toMutableList()
                        updated[index] = set.copy(reps = v)
                        onChanged(block.copy(sets = updated))
                    },
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Remove set",
                    tint = AppColors.TextTertiary,
                    modifier = Modifier.width(26.dp).clickable {
                        val updated = block.sets.toMutableList()
                        updated.removeAt(index)
                        if (updated.isEmpty()) updated.add(SetEntry())
                        onChanged(block.copy(sets = updated))
                    }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable {
                onChanged(block.copy(sets = (block.sets + SetEntry()).toMutableList()))
            }
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add set", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    BasicTextField(
        value = value,
        onValueChange = { raw -> onValueChange(raw.filter { it.isDigit() || it == '.' }.take(6)) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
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

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                modifier = Modifier.size(22.dp).clickable(onClick = onBack)
            )
            Spacer(Modifier.width(14.dp))
            Text(
                "Add exercise",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = AppColors.TextTertiary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text("Search exercises", style = MaterialTheme.typography.bodyMedium, color = AppColors.TextTertiary)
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
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Clear search",
                    tint = AppColors.TextTertiary,
                    modifier = Modifier.size(15.dp).clickable { query = "" }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill(
                label = equipmentFilter ?: "Equipment",
                active = equipmentFilter != null,
                modifier = Modifier.weight(1f),
                onClick = { showEquipmentSheet = true }
            )
            FilterPill(
                label = muscleFilter?.replaceFirstChar { it.uppercase() } ?: "Muscle group",
                active = muscleFilter != null,
                modifier = Modifier.weight(1f),
                onClick = { showMuscleSheet = true }
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(
            if (filtered.size == 1) "1 exercise" else "${filtered.size} exercises",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(start = 2.dp, bottom = 6.dp)
        )

        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Filled.SearchOff, contentDescription = null, tint = AppColors.TextTertiary, modifier = Modifier.size(28.dp))
                Spacer(Modifier.height(12.dp))
                Text("No matches", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Try a different search or clear a filter",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 14.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(filtered, key = { _, e -> e.id }) { index, exercise ->
                    val alreadyAdded = exercise.id in alreadySelected
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable(enabled = !alreadyAdded) { onSelect(exercise) }
                            .padding(vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(exercise.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            val details = listOfNotNull(exercise.muscle_group, exercise.equipment_type).joinToString(" · ")
                            if (details.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(details, style = MaterialTheme.typography.bodySmall, color = AppColors.TextTertiary)
                            }
                        }
                        if (alreadyAdded) {
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                    .background(AppColors.AccentContainer)
                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                            ) {
                                Text("Added", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp), fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    if (index < filtered.lastIndex) HorizontalDivider(color = AppColors.Divider)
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

@Composable
private fun FilterPill(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) AppColors.AccentContainer else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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
