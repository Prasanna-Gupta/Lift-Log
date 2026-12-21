package com.asur.gymapp.diet

import com.asur.gymapp.core.MainDispatcherTest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlin.test.Test
import kotlin.test.assertEquals

class DietBurnedRefreshTest : MainDispatcherTest() {

    @Test
    fun aHealthSyncRefreshesBurnedCalories() = runVmTest {
        var burned = 0
        val synced = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val vm = DietLogViewModel(
            today = { "2026-12-21" },
            fetchEntries = { emptyList() },
            fetchBurned = { burned },
            fetchProfile = { null },
            fetchWeightKg = { null },
            healthSynced = synced,
        )
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.caloriesBurned)

        burned = 310
        synced.emit(Unit)
        advanceUntilIdle()
        assertEquals(310, vm.uiState.value.caloriesBurned)
    }

    @Test
    fun aFailedRefreshKeepsTheLastValue() = runVmTest {
        var fail = false
        val synced = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val vm = DietLogViewModel(
            today = { "2026-12-21" },
            fetchEntries = { emptyList() },
            fetchBurned = { if (fail) error("offline") else 200 },
            fetchProfile = { null },
            fetchWeightKg = { null },
            healthSynced = synced,
        )
        advanceUntilIdle()
        fail = true
        synced.emit(Unit)
        advanceUntilIdle()
        assertEquals(200, vm.uiState.value.caloriesBurned)
    }
}
