package com.asur.gymapp.feed

import com.asur.gymapp.core.MainDispatcherTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class DetailViewModelTest : MainDispatcherTest() {

    private class TestDetailViewModel(fetch: suspend (String) -> String?) : DetailViewModel<String>(fetch)

    @Test
    fun loadsTheItem() = runVmTest {
        val vm = TestDetailViewModel { "workout $it" }
        vm.show("w1")
        assertIs<DetailState.Loading>(vm.uiState.value.state)
        advanceUntilIdle()
        assertEquals("w1", vm.uiState.value.id)
        assertEquals("workout w1", assertIs<DetailState.Loaded<String>>(vm.uiState.value.state).value)
    }

    @Test
    fun missingItemIsNotFound() = runVmTest {
        val vm = TestDetailViewModel { null }
        vm.show("gone")
        advanceUntilIdle()
        assertIs<DetailState.NotFound>(vm.uiState.value.state)
    }

    @Test
    fun failureCanBeRetried() = runVmTest {
        var fail = true
        val vm = TestDetailViewModel { if (fail) throw IllegalStateException("offline") else "ok" }
        vm.show("w1")
        advanceUntilIdle()
        assertIs<DetailState.Failed>(vm.uiState.value.state)
        fail = false
        vm.retry()
        advanceUntilIdle()
        assertIs<DetailState.Loaded<String>>(vm.uiState.value.state)
    }

    @Test
    fun reopeningTheSameItemDoesNotRefetch() = runVmTest {
        var fetches = 0
        val vm = TestDetailViewModel { fetches++; it }
        vm.show("w1")
        advanceUntilIdle()
        vm.show("w1")
        advanceUntilIdle()
        assertEquals(1, fetches)
    }

    @Test
    fun openingAnotherItemNeverShowsTheFirst() = runVmTest {
        val slow = CompletableDeferred<String>()
        val vm = TestDetailViewModel { id -> if (id == "w1") slow.await() else id }
        vm.show("w1")
        runCurrent()
        vm.show("w2")
        slow.complete("w1")
        advanceUntilIdle()
        assertEquals("w2", vm.uiState.value.id)
        assertEquals("w2", assertIs<DetailState.Loaded<String>>(vm.uiState.value.state).value)
    }
}
