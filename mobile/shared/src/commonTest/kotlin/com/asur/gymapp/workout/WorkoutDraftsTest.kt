package com.asur.gymapp.workout

import com.asur.gymapp.core.Exercise
import com.asur.gymapp.core.PersistedDraft
import com.asur.gymapp.core.logDateForNow

import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Drafts hold a workout in progress, so a mistake here loses someone's sets
 * mid-session or writes the wrong ones.
 */
class WorkoutDraftsTest {

    private val bench = Exercise(id = "bench", name = "Bench press", muscle_group = "Chest")
    private val row = Exercise(id = "row", name = "Row")

    private fun block(exercise: Exercise, vararg sets: Pair<String, String>) =
        ExerciseBlock(exercise, sets.map { (w, r) -> SetEntry(w, r) }.toMutableList())

    @Test
    fun onlyCompleteSetsAreSavedAndNumberedWithoutGaps() {
        val saved = setsToSave(
            listOf(
                block(bench, "60" to "10", "" to "", "70" to "8", "80" to ""),
                block(row, "50" to "12"),
            )
        )
        assertEquals(
            listOf(
                SetToSave("bench", 1, 60.0, 10),
                SetToSave("bench", 2, 70.0, 8),
                SetToSave("row", 1, 50.0, 12),
            ),
            saved,
        )
    }

    @Test
    fun blankWorkoutHasNothingToSave() {
        assertEquals(emptyList(), setsToSave(listOf(block(bench, "" to ""), block(row, "x" to "5"))))
    }

    private val persisted = WorkoutDraft(
        id = "d1",
        title = "Push",
        blocks = listOf(block(bench, "60" to "10", "70" to "8")),
        lastEditedDate = "2026-12-18",
    ).toPersisted()

    @Test
    fun sameDayDraftKeepsItsNumbers() {
        val restored = persisted.restoreFor("2026-12-18")
        assertEquals(listOf(SetEntry("60", "10"), SetEntry("70", "8")), restored.blocks.single().sets)
    }

    @Test
    fun draftFromAnotherDayKeepsRowsButClearsNumbers() {
        val restored = persisted.restoreFor("2026-12-19")
        assertEquals(listOf(SetEntry(), SetEntry()), restored.blocks.single().sets)
        assertEquals("Bench press", restored.blocks.single().exercise.name)
        assertEquals("Chest", restored.blocks.single().exercise.muscle_group)
        assertEquals("2026-12-19", restored.lastEditedDate)
    }

    @Test
    fun aDraftStoredByAnOlderBuildStillLoads() {
        // Exactly what 1.0.3 wrote, before savedWorkout existed.
        val json = """[{"id":"draft_0_1","title":"Push","blocks":[{"exerciseId":"bench","exerciseName":"Bench press",""" +
            """"muscleGroup":"Chest","equipmentType":null,"sets":[{"weight":"60","reps":"10"}]}],"lastEditedDate":"2026-12-18"}]"""
        val draft = Json.decodeFromString<List<PersistedDraft>>(json).single()
        assertNull(draft.savedWorkoutFor("2026-12-18", "u1"))
        val restored = draft.restoreFor("2026-12-18")
        assertEquals("Push", restored.title)
        assertEquals(SetEntry("60", "10"), restored.blocks.single().sets.single())
    }

    @Test
    fun aSessionPastMidnightIsStillTheSameDay() {
        // At 00:30 on the 19th the log date is still the 18th, so a draft
        // edited at 23:50 must keep its sets. With calendar dates it didn't.
        val logDate = logDateForNow(kotlinx.datetime.LocalDateTime(2026, 12, 19, 0, 30))
        val restored = persisted.restoreFor(logDate)
        assertEquals(SetEntry("60", "10"), restored.blocks.single().sets.first())
    }

    @Test
    fun defaultTitleIsTheWeekday() {
        assertEquals("Saturday", defaultTitleFor(LocalDate(2026, 12, 19)))
        assertEquals("Monday", defaultTitleFor(LocalDate(2026, 12, 14)))
    }

    private fun draft(title: String, vararg blocks: ExerciseBlock) =
        WorkoutDraft(id = "d", title = title, blocks = blocks.toList(), lastEditedDate = "2026-12-19")

    @Test
    fun savingTheSameWorkoutAgainHasNothingToDo() {
        val saved = savedWorkoutOf(draft("Push", block(bench, "60" to "10")), "2026-12-19", "w1")
        assertTrue(isAlreadySaved(saved, draft("Push", block(bench, "60" to "10")), "2026-12-19"))
        // A blank row doesn't change what would be written.
        assertTrue(isAlreadySaved(saved, draft("Push", block(bench, "60" to "10", "" to "")), "2026-12-19"))
    }

    @Test
    fun changedSetsANewNameOrANewDayCanBeSaved() {
        val saved = savedWorkoutOf(draft("Push", block(bench, "60" to "10")), "2026-12-19", "w1")
        assertFalse(isAlreadySaved(saved, draft("Push", block(bench, "60" to "10", "65" to "8")), "2026-12-19"))
        assertFalse(isAlreadySaved(saved, draft("Chest day", block(bench, "60" to "10")), "2026-12-19"))
        assertFalse(isAlreadySaved(saved, draft("Push", block(bench, "60" to "10")), "2026-12-20"))
        assertFalse(isAlreadySaved(null, draft("Push", block(bench, "60" to "10")), "2026-12-19"))
    }

    @Test
    fun aResaveTheSameDayUpdatesTheLoggedWorkout() {
        val saved = savedWorkoutOf(draft("Push", block(bench, "60" to "10")), "2026-12-19", "w1")
        assertEquals("w1", workoutToReplace(saved, "2026-12-19"))
        assertNull(workoutToReplace(saved, "2026-12-20"))
        assertNull(workoutToReplace(null, "2026-12-19"))
    }
}
