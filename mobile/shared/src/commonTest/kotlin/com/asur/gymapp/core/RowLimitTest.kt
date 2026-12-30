package com.asur.gymapp.core

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Both helpers against a fake server that cuts every response at 1,000 rows, as Supabase does. */
class RowLimitTest {

    private var requests = 0

    private fun pageOf(rows: List<Int>, range: LongRange): List<Int> {
        requests++
        return rows.drop(range.first.toInt()).take((range.last - range.first + 1).toInt()).take(1000)
    }

    @Test
    fun aListThatFitsTakesOneRequest() = runTest {
        val rows = List(873) { it }
        assertEquals(rows, fetchAllPages { pageOf(rows, it) })
        assertEquals(1, requests)
    }

    @Test
    fun rowsPastTheLimitAreLoaded() = runTest {
        for (count in listOf(0, 999, 1000, 1001, 2350)) {
            val rows = List(count) { it }
            assertEquals(rows, fetchAllPages { pageOf(rows, it) }, "$count rows")
        }
    }

    /** Sets of the given workouts as "workout:set", cut at 1,000. */
    private fun setsOf(setsPerWorkout: Map<String, Int>, ids: List<String>): List<String> {
        requests++
        return ids.flatMap { id -> List(setsPerWorkout.getValue(id)) { "$id:$it" } }.take(1000)
    }

    private fun allSets(setsPerWorkout: Map<String, Int>) =
        setsPerWorkout.flatMap { (id, count) -> List(count) { "$id:$it" } }

    @Test
    fun ordinaryHistoryTakesOneRequestPerBatch() = runTest {
        val history = (1..100).associate { "w$it" to 20 }
        assertEquals(allSets(history), fetchAllForIds(history.keys.toList(), 40) { setsOf(history, it) })
        assertEquals(3, requests)
    }

    @Test
    fun aFullBatchIsSplitUntilNothingIsMissing() = runTest {
        // 30 sets a workout is 1,200 per batch of 40; one workout is far bigger than the rest.
        val history = (1..90).associate { "w$it" to if (it == 7) 700 else 30 }
        assertEquals(allSets(history), fetchAllForIds(history.keys.toList(), 40) { setsOf(history, it) })
    }

    @Test
    fun noWorkoutsMeansNoRequest() = runTest {
        assertEquals(emptyList(), fetchAllForIds(emptyList(), 40) { setsOf(emptyMap(), it) })
        assertEquals(0, requests)
    }
}
