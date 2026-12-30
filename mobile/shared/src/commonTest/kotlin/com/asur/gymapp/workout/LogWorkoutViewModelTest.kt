package com.asur.gymapp.workout

import com.asur.gymapp.core.Exercise
import com.asur.gymapp.core.MainDispatcherTest
import com.asur.gymapp.core.PersistedDraft
import com.asur.gymapp.core.WorkoutTemplateRow
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LogWorkoutViewModelTest : MainDispatcherTest() {

    private val bench = Exercise(id = "e1", name = "Bench press", muscle_group = "chest")
    private val squat = Exercise(id = "e2", name = "Squat", muscle_group = "legs")
    private val template = WorkoutTemplateRow(id = "t1", user_id = "u1", name = "Push")

    private data class SaveCall(val title: String, val date: String, val replacing: String?, val sets: Int)

    private inner class Fake {
        var date = "2026-12-20"
        var userId = "u1"
        var persisted: List<PersistedDraft> = emptyList()
        val saves = mutableListOf<SaveCall>()
        var saveError: Exception? = null
        var templateUpdated = true
        var failExercises = false
        var failSummary = false
        var templateFetches = 0
        var nextWorkout = 1

        fun vm(
            save: (suspend (String, List<ExerciseBlock>, String, String?) -> SaveWorkoutResult)? = null,
            fetchTemplateExercisesFor: suspend (String) -> List<Exercise> = { templateFetches++; listOf(bench, squat) },
            fetchTemplateList: suspend () -> TemplatesState.Loaded = { TemplatesState.Loaded(listOf(template), mapOf("t1" to 2)) },
        ) = LogWorkoutViewModel(
            today = { date },
            loadDrafts = { persisted },
            // Through JSON, as on the phone.
            storeDrafts = { persisted = Json.decodeFromString(Json.encodeToString(it)) },
            currentUserId = { userId },
            fetchExercises = { if (failExercises) throw IllegalStateException("offline") else listOf(bench, squat) },
            fetchSummary = {
                if (failSummary) throw IllegalStateException("offline")
                mapOf("Push" to "2026-12-18") to TodayLogStatus(hasLoggedToday = true, exerciseCount = 2)
            },
            fetchTemplateList = fetchTemplateList,
            fetchTemplateExercisesFor = fetchTemplateExercisesFor,
            save = save ?: { title, blocks, d, replacing ->
                saveError?.let { throw it }
                saves += SaveCall(title, d, replacing, setsToSave(blocks).size)
                SaveWorkoutResult(replacing ?: "w${nextWorkout++}", templateUpdated)
            },
        )
    }

    /** Adds bench press with one filled set to the first draft and returns its id. */
    private fun LogWorkoutViewModel.fillFirstDraft(weight: String = "60", reps: String = "8"): String {
        val id = uiState.value.drafts.first().id
        addExercise(id, bench)
        updateDraft(id) { d -> d.copy(blocks = d.blocks.map { it.copy(sets = mutableListOf(SetEntry(weight, reps))) }) }
        return id
    }

    @Test
    fun firstLaunchStartsWithTodaysDay() = runVmTest {
        val vm = Fake().vm()
        val draft = vm.uiState.value.drafts.single()
        assertEquals("Sunday", draft.title)
        assertEquals("2026-12-20", vm.uiState.value.today)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.exercises.size)
    }

    @Test
    fun draftsComeBackAfterARestart() = runVmTest {
        val fake = Fake()
        val first = fake.vm()
        first.fillFirstDraft()
        first.updateDraft(first.uiState.value.drafts.first().id) { it.copy(title = "Chest day") }

        val restarted = fake.vm()
        val draft = restarted.uiState.value.drafts.single()
        assertEquals("Chest day", draft.title)
        assertEquals("Bench press", draft.blocks.single().exercise.name)
        assertEquals(SetEntry("60", "8"), draft.blocks.single().sets.single())
    }

    @Test
    fun addingAnExerciseReturnsToTheBuilder() = runVmTest {
        val vm = Fake().vm()
        val id = vm.uiState.value.drafts.first().id
        vm.openPicker(id)
        assertEquals(LogScreen.Picker(id), vm.uiState.value.screen)
        vm.addExercise(id, squat)
        assertEquals(LogScreen.Builder(id), vm.uiState.value.screen)
        assertEquals(listOf("Squat"), vm.uiState.value.draft(id)!!.blocks.map { it.exercise.name })
    }

    @Test
    fun theLastDayCannotBeRemoved() = runVmTest {
        val vm = Fake().vm()
        vm.removeDraft(vm.uiState.value.drafts.single().id)
        assertEquals(1, vm.uiState.value.drafts.size)
        vm.addBlankDay()
        vm.removeDraft(vm.uiState.value.drafts.first().id)
        assertEquals(1, vm.uiState.value.drafts.size)
    }

    @Test
    fun newDaysGoToTheTop() = runVmTest {
        val vm = Fake().vm()
        vm.openNewDay()
        vm.addBlankDay()
        assertEquals("New workout", vm.uiState.value.drafts.first().title)
        assertNull(vm.uiState.value.templates)
    }

    @Test
    fun newDaySheetLoadsTemplates() = runVmTest {
        val vm = Fake().vm()
        vm.openNewDay()
        assertIs<TemplatesState.Loading>(vm.uiState.value.templates)
        advanceUntilIdle()
        val loaded = assertIs<TemplatesState.Loaded>(vm.uiState.value.templates)
        assertEquals(2, loaded.exerciseCounts["t1"])
    }

    @Test
    fun templatesArrivingAfterTheSheetClosedDoNotReopenIt() = runVmTest {
        val gate = CompletableDeferred<TemplatesState.Loaded>()
        val vm = Fake().vm(fetchTemplateList = { gate.await() })
        vm.openNewDay()
        runCurrent()
        vm.closeNewDay()
        gate.complete(TemplatesState.Loaded(emptyList(), emptyMap()))
        advanceUntilIdle()
        assertNull(vm.uiState.value.templates)
    }

    @Test
    fun templateFailureShowsInTheSheet() = runVmTest {
        val vm = Fake().vm(fetchTemplateList = { throw IllegalStateException("offline") })
        vm.openNewDay()
        advanceUntilIdle()
        assertIs<TemplatesState.Failed>(vm.uiState.value.templates)
    }

    @Test
    fun aTemplateTappedTwiceAddsOneDay() = runVmTest {
        val fake = Fake()
        val gate = CompletableDeferred<List<Exercise>>()
        val vm = fake.vm(fetchTemplateExercisesFor = { fake.templateFetches++; gate.await() })
        vm.openNewDay()
        advanceUntilIdle()
        vm.addFromTemplate(template)
        runCurrent()
        vm.addFromTemplate(template)
        gate.complete(listOf(bench, squat))
        advanceUntilIdle()
        assertEquals(1, fake.templateFetches)
        assertEquals(2, vm.uiState.value.drafts.size)
        val added = vm.uiState.value.drafts.first()
        assertEquals("Push", added.title)
        assertEquals(listOf("Bench press", "Squat"), added.blocks.map { it.exercise.name })
        assertNull(vm.uiState.value.templates)
    }

    @Test
    fun failedTemplateOpenSaysSoAndAllowsAnotherTry() = runVmTest {
        val vm = Fake().vm(fetchTemplateExercisesFor = { throw IllegalStateException("offline") })
        vm.openNewDay()
        advanceUntilIdle()
        vm.addFromTemplate(template)
        advanceUntilIdle()
        assertIs<TemplatesState.Failed>(vm.uiState.value.templates)
        assertFalse(vm.uiState.value.addingFromTemplate)
        assertEquals(1, vm.uiState.value.drafts.size)
    }

    @Test
    fun blankSetsAreNotSaved() = runVmTest {
        val fake = Fake()
        val vm = fake.vm()
        val id = vm.uiState.value.drafts.first().id
        vm.addExercise(id, bench)
        vm.onSave(id)
        advanceUntilIdle()
        assertTrue(fake.saves.isEmpty())
        assertEquals("Add weight and reps to at least one set first", vm.uiState.value.statusMessage)
    }

    @Test
    fun saveThenSaveAgainWithoutChangesDoesNothing() = runVmTest {
        val fake = Fake()
        val vm = fake.vm()
        val id = vm.fillFirstDraft()
        vm.onSave(id)
        assertTrue(vm.uiState.value.saving)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.saving)
        assertEquals("Saved!", vm.uiState.value.statusMessage)
        assertEquals(listOf(SaveCall("Sunday", "2026-12-20", null, 1)), fake.saves)
        assertTrue(vm.uiState.value.isSaved(vm.uiState.value.draft(id)!!))

        vm.onSave(id)
        advanceUntilIdle()
        assertEquals(1, fake.saves.size)
        assertEquals("Already saved", vm.uiState.value.statusMessage)
    }

    @Test
    fun renamingAfterSavingUpdatesTheSameWorkout() = runVmTest {
        val fake = Fake()
        val vm = fake.vm()
        val id = vm.fillFirstDraft()
        vm.onSave(id)
        advanceUntilIdle()
        vm.updateDraft(id) { it.copy(title = "Chest day") }
        assertFalse(vm.uiState.value.isSaved(vm.uiState.value.draft(id)!!))
        vm.onSave(id)
        advanceUntilIdle()
        assertEquals(SaveCall("Chest day", "2026-12-20", "w1", 1), fake.saves.last())
        assertEquals("Updated!", vm.uiState.value.statusMessage)
    }

    @Test
    fun theNextDayStartsANewWorkout() = runVmTest {
        val fake = Fake()
        val vm = fake.vm()
        val id = vm.fillFirstDraft()
        vm.onSave(id)
        advanceUntilIdle()
        fake.date = "2026-12-21"
        vm.onSave(id)
        advanceUntilIdle()
        assertEquals(SaveCall("Sunday", "2026-12-21", null, 1), fake.saves.last())
        assertEquals("2026-12-21", vm.uiState.value.today)
    }

    @Test
    fun renamingAfterReopeningTheAppUpdatesTheSameWorkout() = runVmTest {
        val fake = Fake()
        val first = fake.vm()
        val id = first.fillFirstDraft()
        first.onSave(id)
        advanceUntilIdle()

        val reopened = fake.vm()
        assertTrue(reopened.uiState.value.isSaved(reopened.uiState.value.draft(id)!!))
        reopened.updateDraft(id) { it.copy(title = "Chest day") }
        reopened.onSave(id)
        advanceUntilIdle()
        assertEquals(SaveCall("Chest day", "2026-12-20", "w1", 1), fake.saves.last())

        // The edit and the second save were stored too.
        val again = fake.vm()
        assertTrue(again.uiState.value.isSaved(again.uiState.value.draft(id)!!))
        assertEquals("w1", again.uiState.value.savedWorkouts[id]?.workoutId)
    }

    @Test
    fun reopeningTheNextDayStartsANewWorkout() = runVmTest {
        val fake = Fake()
        val first = fake.vm()
        val id = first.fillFirstDraft()
        first.onSave(id)
        advanceUntilIdle()

        fake.date = "2026-12-21"
        val reopened = fake.vm()
        assertTrue(reopened.uiState.value.savedWorkouts.isEmpty())
        reopened.updateDraft(id) { d ->
            d.copy(title = "Chest day", blocks = d.blocks.map { it.copy(sets = mutableListOf(SetEntry("62.5", "8"))) })
        }
        reopened.onSave(id)
        advanceUntilIdle()
        assertEquals(SaveCall("Chest day", "2026-12-21", null, 1), fake.saves.last())
    }

    @Test
    fun aDraftSavedWithoutEditsTodayReopensWithItsNumbers() = runVmTest {
        val fake = Fake()
        val vm = fake.vm()
        val id = vm.fillFirstDraft()
        fake.date = "2026-12-21"
        vm.onSave(id)
        advanceUntilIdle()

        val reopened = fake.vm()
        assertEquals(SetEntry("60", "8"), reopened.uiState.value.draft(id)!!.blocks.single().sets.single())
        assertEquals("w1", reopened.uiState.value.savedWorkouts[id]?.workoutId)
    }

    @Test
    fun anotherAccountOnThePhoneDoesNotSeeTheDraftAsSaved() = runVmTest {
        val fake = Fake()
        val first = fake.vm()
        val id = first.fillFirstDraft()
        first.onSave(id)
        advanceUntilIdle()

        fake.userId = "u2"
        val other = fake.vm()
        assertFalse(other.uiState.value.isSaved(other.uiState.value.draft(id)!!))
        other.onSave(id)
        advanceUntilIdle()
        assertNull(fake.saves.last().replacing)
    }

    @Test
    fun aDoubleTapOnSaveSavesOnce() = runVmTest {
        val fake = Fake()
        val vm = fake.vm()
        val id = vm.fillFirstDraft()
        vm.onSave(id)
        vm.onSave(id)
        advanceUntilIdle()
        assertEquals(1, fake.saves.size)
    }

    @Test
    fun editsMadeDuringASaveStillCountAsUnsaved() = runVmTest {
        val gate = CompletableDeferred<SaveWorkoutResult>()
        val vm = Fake().vm(save = { _, _, _, _ -> gate.await() })
        val id = vm.fillFirstDraft()
        vm.onSave(id)
        runCurrent()
        vm.updateDraft(id) { d -> d.copy(blocks = d.blocks.map { it.copy(sets = mutableListOf(SetEntry("65", "8"))) }) }
        gate.complete(SaveWorkoutResult("w1", templateUpdated = true))
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isSaved(vm.uiState.value.draft(id)!!))
    }

    @Test
    fun templateRefreshFailingStillCountsAsSaved() = runVmTest {
        val fake = Fake().apply { templateUpdated = false }
        val vm = fake.vm()
        val id = vm.fillFirstDraft()
        vm.onSave(id)
        advanceUntilIdle()
        assertEquals("Saved! (couldn't update the template)", vm.uiState.value.statusMessage)
        assertTrue(vm.uiState.value.isSaved(vm.uiState.value.draft(id)!!))
    }

    @Test
    fun aDuplicateNameGetsAPlainMessage() = runVmTest {
        val fake = Fake().apply {
            saveError = IllegalStateException("duplicate key value violates unique constraint \"workouts_user_date_title_unique\"")
        }
        val vm = fake.vm()
        val id = vm.fillFirstDraft()
        vm.onSave(id)
        advanceUntilIdle()
        assertEquals("You already logged a workout called \"Sunday\" today. Pick another name.", vm.uiState.value.statusMessage)
        assertFalse(vm.uiState.value.saving)
    }

    @Test
    fun otherSaveErrorsAreShown() = runVmTest {
        val fake = Fake().apply { saveError = IllegalStateException("offline") }
        val vm = fake.vm()
        val id = vm.fillFirstDraft()
        vm.onSave(id)
        advanceUntilIdle()
        assertEquals("Error: offline", vm.uiState.value.statusMessage)
        assertFalse(vm.uiState.value.isSaved(vm.uiState.value.draft(id)!!))
    }

    @Test
    fun summaryLoadsAndAFailureKeepsTheLastValues() = runVmTest {
        val fake = Fake()
        val vm = fake.vm()
        vm.refreshSummary()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.todayStatus.hasLoggedToday)
        assertEquals("2026-12-18", vm.uiState.value.lastLoggedDates["Push"])
        fake.failSummary = true
        vm.refreshSummary()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.todayStatus.hasLoggedToday)
    }

    @Test
    fun exercisesFailingIsShownAndThePickerRetries() = runVmTest {
        val fake = Fake().apply { failExercises = true }
        val vm = fake.vm()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.exercisesError)
        fake.failExercises = false
        vm.openPicker(vm.uiState.value.drafts.first().id)
        advanceUntilIdle()
        assertNull(vm.uiState.value.exercisesError)
        assertEquals(2, vm.uiState.value.exercises.size)
    }
}
