package com.asur.gymapp.diet

import com.asur.gymapp.core.FoodDetail
import com.asur.gymapp.core.FoodSearchResult
import com.asur.gymapp.core.FoodServiceException
import com.asur.gymapp.core.MainDispatcherTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FoodSearchViewModelTest : MainDispatcherTest() {

    private fun result(name: String) = FoodSearchResult(fdcId = name.hashCode().toLong(), description = name)

    @Test
    fun typingWaitsForAPauseThenSearchesOnce() = runVmTest {
        val queries = mutableListOf<String>()
        val vm = FoodSearchViewModel(search = { queries += it; listOf(result(it)) }, debounceMillis = 300)
        vm.onQueryChange("o")
        advanceTimeBy(100)
        vm.onQueryChange("oa")
        advanceTimeBy(100)
        vm.onQueryChange("oat")
        advanceTimeBy(299)
        runCurrent()
        assertTrue(queries.isEmpty())
        advanceUntilIdle()
        assertEquals(listOf("oat"), queries)
        assertEquals("oat", vm.uiState.value.resultsQuery)
        assertEquals(listOf("oat"), vm.uiState.value.results?.map { it.description })
    }

    @Test
    fun searchKeySkipsTheWaitAndDoesNotSearchTwice() = runVmTest {
        val queries = mutableListOf<String>()
        val vm = FoodSearchViewModel(search = { queries += it; emptyList() })
        vm.onQueryChange("rice")
        vm.onSearchAction()
        advanceUntilIdle()
        assertEquals(listOf("rice"), queries)
    }

    @Test
    fun aSlowOlderSearchCannotReplaceANewerOne() = runVmTest {
        val vm = FoodSearchViewModel(
            search = { q -> if (q == "egg") { delay(5_000); listOf(result("egg")) } else listOf(result(q)) },
            debounceMillis = 0,
        )
        vm.onQueryChange("egg")
        runCurrent()
        vm.onQueryChange("eggs")
        advanceUntilIdle()
        assertEquals("eggs", vm.uiState.value.resultsQuery)
        assertEquals(listOf("eggs"), vm.uiState.value.results?.map { it.description })
        assertFalse(vm.uiState.value.searching)
    }

    @Test
    fun clearingTheQueryCancelsAndClears() = runVmTest {
        var searched = 0
        val vm = FoodSearchViewModel(search = { searched++; listOf(result(it)) })
        vm.onQueryChange("milk")
        vm.onQueryChange("")
        advanceUntilIdle()
        assertEquals(0, searched)
        assertNull(vm.uiState.value.results)
    }

    @Test
    fun failedSearchShowsAnError() = runVmTest {
        val vm = FoodSearchViewModel(search = { throw IllegalStateException("offline") })
        vm.onQueryChange("milk")
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.error)
        assertFalse(vm.uiState.value.searching)
    }

    @Test
    fun pickingAResultLoadsItsPortionsOnceEvenIfTappedTwice() = runVmTest {
        val gate = CompletableDeferred<FoodDetail>()
        var loads = 0
        val vm = FoodSearchViewModel(search = { emptyList() }, loadFood = { loads++; gate.await() })
        vm.onResultClicked(1L)
        runCurrent()
        vm.onResultClicked(2L)
        runCurrent()
        assertTrue(vm.uiState.value.loadingFood)
        gate.complete(FoodDetail(fdcId = 1L, description = "Oats"))
        advanceUntilIdle()
        assertEquals(1, loads)
        assertEquals("Oats", vm.uiState.value.selectedFood?.description)
        vm.onPortionPickerBack()
        assertNull(vm.uiState.value.selectedFood)
    }

    @Test
    fun exitResetsEverythingForTheNextVisit() = runVmTest {
        val vm = FoodSearchViewModel(search = { listOf(result(it)) }, loadFood = { FoodDetail(it, "Oats") })
        vm.onQueryChange("oats")
        advanceUntilIdle()
        vm.onResultClicked(1L)
        advanceUntilIdle()
        vm.onExit()
        assertEquals(FoodSearchUiState(), vm.uiState.value)
    }

    @Test
    fun foodServerProblemsShowTheirPlainMessage() = runVmTest {
        val vm = FoodSearchViewModel(
            search = { throw FoodServiceException("Too many searches. Wait a moment and try again.") },
            loadFood = { throw FoodServiceException("That food isn't in the database anymore.") },
        )
        vm.onQueryChange("milk")
        advanceUntilIdle()
        assertEquals("Too many searches. Wait a moment and try again.", vm.uiState.value.error)
        vm.onResultClicked(1L)
        advanceUntilIdle()
        assertEquals("That food isn't in the database anymore.", vm.uiState.value.error)
    }
}
