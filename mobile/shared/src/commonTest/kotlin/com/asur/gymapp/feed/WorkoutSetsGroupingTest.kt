package com.asur.gymapp.feed

import com.asur.gymapp.core.Exercise
import com.asur.gymapp.core.ExerciseNameOnly
import com.asur.gymapp.core.SetWithExercise

import kotlin.test.Test
import kotlin.test.assertEquals

/** How a friend's workout is laid out on the feed detail screen. */
class WorkoutSetsGroupingTest {

    private fun set(exercise: String, number: Int?, name: String? = exercise.uppercase()) = SetWithExercise(
        workout_id = "w",
        exercise_id = exercise,
        set_number = number,
        weight = 50.0,
        reps = 8,
        exercises = name?.let { ExerciseNameOnly(it) },
    )

    @Test
    fun exercisesKeepTheOrderTheyFirstAppearIn() {
        val grouped = groupWorkoutSets(listOf(set("squat", 1), set("bench", 1), set("squat", 2)))
        assertEquals(listOf("squat", "bench"), grouped.map { it.exerciseId })
        assertEquals(listOf("SQUAT", "BENCH"), grouped.map { it.name })
    }

    @Test
    fun setsAreInSetOrderWithUnnumberedLast() {
        val grouped = groupWorkoutSets(listOf(set("row", 3), set("row", null), set("row", 1), set("row", 2)))
        assertEquals(listOf(1, 2, 3, null), grouped.single().sets.map { it.set_number })
    }

    @Test
    fun nameComesFromAnySetThatHasIt() {
        val grouped = groupWorkoutSets(listOf(set("curl", 1, name = null), set("curl", 2, name = "Curl")))
        assertEquals("Curl", grouped.single().name)
    }

    @Test
    fun missingNameFallsBackToExercise() {
        val grouped = groupWorkoutSets(listOf(set("x", 1, name = null)))
        assertEquals("Exercise", grouped.single().name)
    }

    @Test
    fun noSetsNoCards() {
        assertEquals(emptyList(), groupWorkoutSets(emptyList()))
    }
}
