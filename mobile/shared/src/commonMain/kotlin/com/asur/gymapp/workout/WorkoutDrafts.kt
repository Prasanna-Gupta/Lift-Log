package com.asur.gymapp.workout

import com.asur.gymapp.core.Exercise
import com.asur.gymapp.core.PersistedDraft
import com.asur.gymapp.core.PersistedExerciseBlock
import com.asur.gymapp.core.PersistedSavedSet
import com.asur.gymapp.core.PersistedSavedWorkout
import com.asur.gymapp.core.PersistedSetEntry

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlin.time.Clock

data class SetEntry(val weight: String = "", val reps: String = "")
data class ExerciseBlock(val exercise: Exercise, val sets: MutableList<SetEntry> = mutableListOf(SetEntry()))
data class WorkoutDraft(val id: String, val title: String, val blocks: List<ExerciseBlock> = emptyList(), val lastEditedDate: String)

/** A set that will be written: both numbers present and parseable. */
data class SetToSave(val exerciseId: String, val setNumber: Int, val weight: Double, val reps: Int)

/**
 * The sets a save will write. Rows missing a weight or reps are skipped, and
 * the kept rows are numbered 1, 2, 3 per exercise. Numbering by row position
 * (as before) turned [filled, empty, filled] into sets 1 and 3.
 */
fun setsToSave(blocks: List<ExerciseBlock>): List<SetToSave> = blocks.flatMap { block ->
    block.sets
        .mapNotNull { set ->
            val weight = set.weight.toDoubleOrNull() ?: return@mapNotNull null
            val reps = set.reps.toIntOrNull() ?: return@mapNotNull null
            weight to reps
        }
        .mapIndexed { index, (weight, reps) -> SetToSave(block.exercise.id, index + 1, weight, reps) }
}

/** What a successful save wrote, and the workout it went to. */
data class SavedWorkout(val workoutId: String, val date: String, val title: String, val sets: List<SetToSave>)

fun savedWorkoutOf(draft: WorkoutDraft, date: String, workoutId: String): SavedWorkout =
    SavedWorkout(workoutId, date, draft.title, setsToSave(draft.blocks))

/**
 * True when saving [draft] on [date] would write exactly what was already
 * saved, so Save has nothing to do. Blank rows don't count as a change.
 */
fun isAlreadySaved(saved: SavedWorkout?, draft: WorkoutDraft, date: String): Boolean =
    saved != null && saved.date == date && saved.title == draft.title && saved.sets == setsToSave(draft.blocks)

/**
 * The workout a save should update instead of adding a new one: the one this
 * draft logged earlier on the same log date. Without it, renaming a draft
 * after saving it logged the day twice. A new day starts a new workout.
 */
fun workoutToReplace(saved: SavedWorkout?, date: String): String? = saved?.takeIf { it.date == date }?.workoutId

fun defaultTitleFor(date: LocalDate): String = when (date.dayOfWeek) {
    DayOfWeek.MONDAY -> "Monday"
    DayOfWeek.TUESDAY -> "Tuesday"
    DayOfWeek.WEDNESDAY -> "Wednesday"
    DayOfWeek.THURSDAY -> "Thursday"
    DayOfWeek.FRIDAY -> "Friday"
    DayOfWeek.SATURDAY -> "Saturday"
    DayOfWeek.SUNDAY -> "Sunday"
}

private var draftIdCounter = 0
fun newDraftId(): String = "draft_${draftIdCounter++}_${Clock.System.now().toEpochMilliseconds()}"

fun WorkoutDraft.toPersisted(savedWorkout: PersistedSavedWorkout? = null): PersistedDraft = PersistedDraft(
    id = id,
    title = title,
    lastEditedDate = lastEditedDate,
    savedWorkout = savedWorkout,
    blocks = blocks.map { block ->
        PersistedExerciseBlock(
            exerciseId = block.exercise.id,
            exerciseName = block.exercise.name,
            muscleGroup = block.exercise.muscle_group,
            equipmentType = block.exercise.equipment_type,
            sets = block.sets.map { PersistedSetEntry(it.weight, it.reps) }
        )
    }
)

fun SavedWorkout.toPersisted(userId: String): PersistedSavedWorkout = PersistedSavedWorkout(
    userId = userId,
    workoutId = workoutId,
    date = date,
    title = title,
    sets = sets.map { PersistedSavedSet(it.exerciseId, it.setNumber, it.weight, it.reps) },
)

/**
 * The workout this draft already logged on [today], so saving it after a
 * restart updates that one. Null on another day, and for another account:
 * drafts stay on the phone when someone else signs in.
 */
fun PersistedDraft.savedWorkoutFor(today: String, userId: String?): SavedWorkout? =
    savedWorkout?.takeIf { it.date == today && it.userId == userId }?.let { saved ->
        SavedWorkout(
            workoutId = saved.workoutId,
            date = saved.date,
            title = saved.title,
            sets = saved.sets.map { SetToSave(it.exerciseId, it.setNumber, it.weight, it.reps) },
        )
    }

/**
 * A saved draft as it should reopen on [today]: same exercises and set rows,
 * with the numbers cleared if it was last edited on another day.
 *
 * [today] is a log date (04:00 rollover). It used to be the calendar date, so
 * a session that ran past midnight had its sets wiped when the app reopened,
 * and the header showed a different day from the one the save used.
 */
fun PersistedDraft.restoreFor(today: String): WorkoutDraft {
    val isStale = lastEditedDate != today
    return WorkoutDraft(
        id = id,
        title = title,
        lastEditedDate = today,
        blocks = blocks.map { pb ->
            ExerciseBlock(
                exercise = Exercise(id = pb.exerciseId, name = pb.exerciseName, muscle_group = pb.muscleGroup, equipment_type = pb.equipmentType),
                sets = pb.sets.map {
                    if (isStale) SetEntry() else SetEntry(it.weight, it.reps)
                }.toMutableList()
            )
        }
    )
}
