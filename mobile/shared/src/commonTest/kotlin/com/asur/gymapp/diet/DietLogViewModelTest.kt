package com.asur.gymapp.diet

import com.asur.gymapp.core.DietLogRow
import com.asur.gymapp.core.MainDispatcherTest
import com.asur.gymapp.core.UserProfileRow
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class DietLogViewModelTest : MainDispatcherTest() {

    private fun row(id: String, date: String = "2026-12-20", kcal: Int = 300) =
        DietLogRow(id = id, user_id = "u1", date = date, calories = kcal, protein_g = 20.0)

    private val entry = NewDietEntry(calories = 250, proteinG = 10.0, fatG = null, fiberG = null, label = "Oats")

    private val profile = UserProfileRow(
        id = "u1", height_cm = 180.0, date_of_birth = "2001-06-01", gender = "male",
        activity_level = "MODERATE", goal = "MAINTAIN",
    )

    /** A fake backend for one user, with today's date under the test's control. */
    private inner class Fake {
        var date = "2026-12-20"
        val stored = mutableMapOf("2026-12-20" to mutableListOf(row("a")))
        var failInsert = false
        var failDelete = false
        var nextId = 1

        fun vm() = DietLogViewModel(
            today = { date },
            fetchEntries = { d -> stored[d].orEmpty().toList() },
            insertEntry = { d, e ->
                if (failInsert) throw IllegalStateException("offline")
                row("n${nextId++}", d, e.calories).also { stored.getOrPut(d) { mutableListOf() } += it }
            },
            deleteEntry = { id ->
                if (failDelete) throw IllegalStateException("offline")
                stored.values.forEach { list -> list.removeAll { it.id == id } }
            },
            fetchBurned = { 120 },
            fetchProfile = { profile },
            fetchWeightKg = { 75.0 },
        )
    }

    @Test
    fun loadsTheDayAndTargets() = runVmTest {
        val vm = Fake().vm()
        assertIs<DietEntriesState.Loading>(vm.uiState.value.entries)
        advanceUntilIdle()
        val state = vm.uiState.value
        assertEquals(listOf("a"), state.loadedEntries.map { it.id })
        assertEquals(120, state.caloriesBurned)
        assertIs<DietTargets.Ready>(state.targets)
    }

    @Test
    fun burnedCaloriesFailingDoesNotFailTheDay() = runVmTest {
        val vm = DietLogViewModel(
            today = { "2026-12-20" }, fetchEntries = { listOf(row("a")) }, fetchBurned = { throw IllegalStateException() },
            fetchProfile = { profile }, fetchWeightKg = { 75.0 },
        )
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.caloriesBurned)
        assertEquals(1, vm.uiState.value.loadedEntries.size)
    }

    @Test
    fun entriesFailingShowsAnErrorAndRetryRecovers() = runVmTest {
        var fail = true
        val vm = DietLogViewModel(
            today = { "2026-12-20" },
            fetchEntries = { if (fail) throw IllegalStateException("offline") else listOf(row("a")) },
            fetchBurned = { 0 }, fetchProfile = { profile }, fetchWeightKg = { 75.0 },
        )
        advanceUntilIdle()
        assertEquals("offline", assertIs<DietEntriesState.Failed>(vm.uiState.value.entries).message)
        fail = false
        vm.retry()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.loadedEntries.size)
    }

    @Test
    fun targetsFailingSaysSoWithoutFailingTheList() = runVmTest {
        val vm = DietLogViewModel(
            today = { "2026-12-20" }, fetchEntries = { emptyList() }, fetchBurned = { 0 },
            fetchProfile = { throw IllegalStateException("offline") }, fetchWeightKg = { 75.0 },
        )
        advanceUntilIdle()
        assertIs<DietTargets.Unavailable>(vm.uiState.value.targets)
        assertIs<DietEntriesState.Loaded>(vm.uiState.value.entries)
    }

    @Test
    fun addingAppendsTheStoredRowWithoutRefetching() = runVmTest {
        val fake = Fake()
        var fetches = 0
        val vm = DietLogViewModel(
            today = { fake.date },
            fetchEntries = { d -> fetches++; fake.stored[d].orEmpty().toList() },
            insertEntry = { d, e -> row("n1", d, e.calories) },
            fetchBurned = { 0 }, fetchProfile = { profile }, fetchWeightKg = { 75.0 },
        )
        advanceUntilIdle()
        vm.onFoodSelected(entry)
        advanceUntilIdle()
        assertEquals(listOf("a", "n1"), vm.uiState.value.loadedEntries.map { it.id })
        assertEquals(550, vm.uiState.value.totals.calories)
        assertEquals(1, fetches)
    }

    @Test
    fun failedAddKeepsTheListAndSaysSo() = runVmTest {
        val fake = Fake().apply { failInsert = true }
        val vm = fake.vm()
        advanceUntilIdle()
        vm.onFoodSelected(entry)
        advanceUntilIdle()
        assertEquals(listOf("a"), vm.uiState.value.loadedEntries.map { it.id })
        assertNotNull(vm.uiState.value.actionError)
    }

    @Test
    fun addingAfterFourAmFilesUnderTheNewDayAndMovesThere() = runVmTest {
        val fake = Fake()
        val vm = fake.vm()
        advanceUntilIdle()
        fake.date = "2026-12-21"
        vm.onFoodSelected(entry)
        advanceUntilIdle()
        assertEquals("2026-12-21", vm.uiState.value.date)
        assertEquals(listOf("2026-12-21"), vm.uiState.value.loadedEntries.map { it.date })
    }

    @Test
    fun resumingOnANewDayReloads() = runVmTest {
        val fake = Fake()
        val vm = fake.vm()
        advanceUntilIdle()
        vm.onResumed()
        advanceUntilIdle()
        assertEquals("2026-12-20", vm.uiState.value.date)
        fake.date = "2026-12-21"
        vm.onResumed()
        advanceUntilIdle()
        assertEquals("2026-12-21", vm.uiState.value.date)
        assertEquals(emptyList(), vm.uiState.value.loadedEntries)
    }

    @Test
    fun deleteRemovesAtOnce() = runVmTest {
        val gate = CompletableDeferred<Unit>()
        val vm = DietLogViewModel(
            today = { "2026-12-20" }, fetchEntries = { listOf(row("a"), row("b")) },
            deleteEntry = { gate.await() }, fetchBurned = { 0 }, fetchProfile = { profile }, fetchWeightKg = { 75.0 },
        )
        advanceUntilIdle()
        vm.onDeleteConfirmed(row("a"))
        runCurrent()
        assertEquals(listOf("b"), vm.uiState.value.loadedEntries.map { it.id })
        gate.complete(Unit)
        advanceUntilIdle()
        assertNull(vm.uiState.value.actionError)
    }

    @Test
    fun failedDeleteBringsTheEntryBack() = runVmTest {
        val fake = Fake().apply { failDelete = true }
        val vm = fake.vm()
        advanceUntilIdle()
        vm.onDeleteConfirmed(row("a"))
        advanceUntilIdle()
        assertEquals(listOf("a"), vm.uiState.value.loadedEntries.map { it.id })
        assertNotNull(vm.uiState.value.actionError)
    }
}
