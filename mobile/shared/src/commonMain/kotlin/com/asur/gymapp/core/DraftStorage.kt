package com.asur.gymapp.core

import kotlinx.serialization.Serializable

@Serializable
data class PersistedSetEntry(val weight: String, val reps: String)

@Serializable
data class PersistedExerciseBlock(
    val exerciseId: String,
    val exerciseName: String,
    val muscleGroup: String?,
    val equipmentType: String?,
    val sets: List<PersistedSetEntry>
)

@Serializable
data class PersistedSavedSet(val exerciseId: String, val setNumber: Int, val weight: Double, val reps: Int)

/** The workout a draft was last saved as, and whose it is. */
@Serializable
data class PersistedSavedWorkout(
    val userId: String,
    val workoutId: String,
    val date: String,
    val title: String,
    val sets: List<PersistedSavedSet>
)

/** Phones hold drafts written by older builds, so any new field needs a default. */
@Serializable
data class PersistedDraft(
    val id: String,
    val title: String,
    val blocks: List<PersistedExerciseBlock>,
    val lastEditedDate: String,
    val savedWorkout: PersistedSavedWorkout? = null
)

expect object DraftStorage {
    fun save(drafts: List<PersistedDraft>)
    fun load(): List<PersistedDraft>
}
