package com.asur.gymapp.workout

import com.asur.gymapp.core.DraftStorage
import com.asur.gymapp.core.Exercise
import com.asur.gymapp.core.PersistedDraft
import com.asur.gymapp.core.TemplateCountRow
import com.asur.gymapp.core.WorkoutTemplateRow
import com.asur.gymapp.core.logDateForNow
import com.asur.gymapp.core.supabase
import com.asur.gymapp.profile.fetchTemplateExercises
import com.asur.gymapp.profile.fetchTemplates

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlin.coroutines.cancellation.CancellationException

sealed interface LogScreen {
    data object Summary : LogScreen
    data class Builder(val draftId: String) : LogScreen
    data class Picker(val draftId: String) : LogScreen
}

/** The "New day" sheet's template list. */
sealed interface TemplatesState {
    data object Loading : TemplatesState
    data class Failed(val message: String) : TemplatesState
    data class Loaded(val templates: List<WorkoutTemplateRow>, val exerciseCounts: Map<String, Int>) : TemplatesState
}

data class LogWorkoutUiState(
    val drafts: List<WorkoutDraft>,
    val screen: LogScreen = LogScreen.Summary,
    val exercises: List<Exercise> = emptyList(),
    val exercisesError: String? = null,
    val saving: Boolean = false,
    /** The last successful save of each draft, by draft id. */
    val savedWorkouts: Map<String, SavedWorkout> = emptyMap(),
    val statusMessage: String? = null,
    val lastLoggedDates: Map<String, String> = emptyMap(),
    val todayStatus: TodayLogStatus = TodayLogStatus(false, 0),
    /** Null while the "New day" sheet is closed. */
    val templates: TemplatesState? = null,
    val addingFromTemplate: Boolean = false,
    /** Today's log date, as the header shows it and the save files it. */
    val today: String,
) {
    fun draft(id: String): WorkoutDraft? = drafts.find { it.id == id }

    fun isSaved(draft: WorkoutDraft): Boolean = isAlreadySaved(savedWorkouts[draft.id], draft, today)
}

/**
 * Holds the workout logger across rotation. Before, turning the phone closed
 * the workout being built and dropped back to the summary.
 *
 * Drafts are still written to [DraftStorage] on every change, so they also
 * survive the app being closed, each with the workout it was last saved as.
 */
class LogWorkoutViewModel(
    private val today: () -> String = { logDateForNow() },
    private val loadDrafts: () -> List<PersistedDraft> = { DraftStorage.load() },
    private val storeDrafts: (List<PersistedDraft>) -> Unit = { DraftStorage.save(it) },
    private val currentUserId: () -> String? = { supabase.auth.currentUserOrNull()?.id },
    private val fetchExercises: suspend () -> List<Exercise> = {
        supabase.postgrest.from("exercises").select().decodeList<Exercise>()
    },
    private val fetchSummary: suspend () -> Pair<Map<String, String>, TodayLogStatus> = {
        coroutineScope {
            val dates = async { fetchLastLoggedDates() }
            val status = async { fetchTodayLogStatus() }
            dates.await() to status.await()
        }
    },
    private val fetchTemplateList: suspend () -> TemplatesState.Loaded = { loadTemplatesWithCounts() },
    private val fetchTemplateExercisesFor: suspend (String) -> List<Exercise> = { fetchTemplateExercises(it) },
    private val save: suspend (title: String, blocks: List<ExerciseBlock>, date: String, replacing: String?) -> SaveWorkoutResult =
        { title, blocks, date, replacing -> saveWorkout(title, blocks, date, replacing) },
) : ViewModel() {

    private val _uiState: MutableStateFlow<LogWorkoutUiState>
    val uiState: StateFlow<LogWorkoutUiState>

    private var summaryJob: Job? = null

    init {
        val date = today()
        val userId = currentUserId()
        val persisted = loadDrafts()
        val saved = persisted.mapNotNull { p -> p.savedWorkoutFor(date, userId)?.let { p.id to it } }.toMap()
        val drafts = persisted.map { it.restoreFor(date) }.ifEmpty {
            listOf(WorkoutDraft(id = newDraftId(), title = defaultTitleFor(LocalDate.parse(date)), lastEditedDate = date))
        }
        _uiState = MutableStateFlow(LogWorkoutUiState(drafts = drafts, savedWorkouts = saved, today = date))
        uiState = _uiState.asStateFlow()
        loadExercises()
    }

    fun loadExercises() {
        viewModelScope.launch {
            _uiState.update { it.copy(exercisesError = null) }
            try {
                val exercises = fetchExercises()
                _uiState.update { it.copy(exercises = exercises) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(exercisesError = "Failed to load exercises: ${e.message}") }
            }
        }
    }

    /** Called once per visit to the summary, so a workout just saved shows up. */
    fun refreshSummary() {
        _uiState.update { it.copy(today = today()) }
        summaryJob?.cancel()
        summaryJob = viewModelScope.launch {
            try {
                val (dates, status) = fetchSummary()
                _uiState.update { it.copy(lastLoggedDates = dates, todayStatus = status) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // These were uncaught and crashed the app offline. They only
                // decorate the cards, so keep the last values rather than
                // interrupting.
            }
        }
    }

    // Navigation

    fun openDraft(id: String) {
        _uiState.update { it.copy(screen = LogScreen.Builder(id), statusMessage = null) }
    }

    fun openPicker(draftId: String) {
        if (_uiState.value.exercises.isEmpty()) loadExercises()
        _uiState.update { it.copy(screen = LogScreen.Picker(draftId)) }
    }

    fun backToBuilder(draftId: String) {
        _uiState.update { it.copy(screen = LogScreen.Builder(draftId)) }
    }

    fun backToSummary() {
        _uiState.update { it.copy(screen = LogScreen.Summary, statusMessage = null) }
    }

    // Draft edits

    fun updateDraft(id: String, change: (WorkoutDraft) -> WorkoutDraft) {
        val date = today()
        setDrafts(_uiState.value.drafts.map { if (it.id == id) change(it).copy(lastEditedDate = date) else it })
    }

    fun addExercise(draftId: String, exercise: Exercise) {
        updateDraft(draftId) { it.copy(blocks = it.blocks + ExerciseBlock(exercise)) }
        backToBuilder(draftId)
    }

    fun removeDraft(id: String) {
        val drafts = _uiState.value.drafts
        if (drafts.size <= 1) return
        setDrafts(drafts.filter { it.id != id })
    }

    private fun setDrafts(drafts: List<WorkoutDraft>) {
        _uiState.update { it.copy(drafts = drafts) }
        persistDrafts()
    }

    private fun persistDrafts() {
        val state = _uiState.value
        val userId = currentUserId()
        storeDrafts(
            state.drafts.map { draft ->
                draft.toPersisted(userId?.let { state.savedWorkouts[draft.id]?.toPersisted(it) })
            }
        )
    }

    // New day sheet

    fun openNewDay() {
        _uiState.update { it.copy(templates = TemplatesState.Loading) }
        viewModelScope.launch {
            val result = try {
                fetchTemplateList()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Uncaught before: opening "New day" offline crashed the app.
                TemplatesState.Failed(e.message ?: "Couldn't load your templates")
            }
            // Only if the sheet is still open.
            _uiState.update { if (it.templates == null) it else it.copy(templates = result) }
        }
    }

    fun closeNewDay() {
        _uiState.update { it.copy(templates = null, addingFromTemplate = false) }
    }

    fun addBlankDay() {
        // New days go to the top of the list, where you'll look for them.
        setDrafts(listOf(WorkoutDraft(id = newDraftId(), title = "New workout", lastEditedDate = today())) + _uiState.value.drafts)
        closeNewDay()
    }

    fun addFromTemplate(template: WorkoutTemplateRow) {
        // A second tap while the first is loading used to add the day twice.
        if (_uiState.value.addingFromTemplate) return
        _uiState.update { it.copy(addingFromTemplate = true) }
        viewModelScope.launch {
            try {
                val exercises = fetchTemplateExercisesFor(template.id)
                setDrafts(
                    listOf(
                        WorkoutDraft(
                            id = newDraftId(),
                            title = template.name,
                            blocks = exercises.map { ExerciseBlock(it) },
                            lastEditedDate = today(),
                        )
                    ) + _uiState.value.drafts
                )
                closeNewDay()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(addingFromTemplate = false, templates = TemplatesState.Failed("Couldn't open that template. ${e.message}"))
                }
            }
        }
    }

    // Saving

    fun onSave(draftId: String) {
        val state = _uiState.value
        val draft = state.draft(draftId) ?: return
        if (state.saving) return
        val date = today()
        if (isAlreadySaved(state.savedWorkouts[draftId], draft, date)) {
            _uiState.update { it.copy(statusMessage = "Already saved") }
            return
        }
        if (setsToSave(draft.blocks).isEmpty()) {
            // Saving with every row blank wrote a workout with no sets: an
            // empty day card that the streak and stats then had to ignore.
            _uiState.update { it.copy(statusMessage = "Add weight and reps to at least one set first") }
            return
        }
        _uiState.update { it.copy(saving = true, statusMessage = null, today = date) }
        val replacing = workoutToReplace(state.savedWorkouts[draftId], date)
        viewModelScope.launch {
            try {
                val result = save(draft.title, draft.blocks, date, replacing)
                // Recorded as it was sent: edits made while the save was in
                // flight aren't part of it, so they still count as unsaved.
                val saved = savedWorkoutOf(draft, date, result.workoutId)
                val message = when {
                    !result.templateUpdated -> "Saved! (couldn't update the template)"
                    replacing != null -> "Updated!"
                    else -> "Saved!"
                }
                _uiState.update {
                    it.copy(
                        saving = false,
                        statusMessage = message,
                        savedWorkouts = it.savedWorkouts + (draftId to saved),
                        // Saving counts as touching the draft. Otherwise one last edited
                        // yesterday reopens with its numbers cleared but still tied to
                        // today's workout, and the next save would overwrite that.
                        drafts = it.drafts.map { d ->
                            if (d.id == draftId) d.copy(lastEditedDate = maxOf(d.lastEditedDate, date)) else d
                        },
                    )
                }
                persistDrafts()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = if (e.message.orEmpty().contains("workouts_user_date_title_unique")) {
                    "You already logged a workout called \"${draft.title.trim()}\" today. Pick another name."
                } else {
                    "Error: ${e.message}"
                }
                _uiState.update { it.copy(saving = false, statusMessage = message) }
            }
        }
    }
}

/** The user's templates and how many exercises each has. */
suspend fun loadTemplatesWithCounts(): TemplatesState.Loaded = coroutineScope {
    val templates = async { fetchTemplates() }
    val counts = async {
        val userId = supabase.auth.currentUserOrNull()?.id ?: return@async emptyMap()
        supabase.postgrest.rpc("get_template_counts", buildJsonObject { put("p_user_id", JsonPrimitive(userId)) })
            .decodeList<TemplateCountRow>()
            .associate { it.template_id to it.exercise_count.toInt() }
    }
    TemplatesState.Loaded(templates.await(), counts.await())
}
