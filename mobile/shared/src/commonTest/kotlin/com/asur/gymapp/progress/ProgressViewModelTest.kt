package com.asur.gymapp.progress

import com.asur.gymapp.core.MainDispatcherTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ProgressViewModelTest : MainDispatcherTest() {

    private fun summary(volume: Double = 0.0) = ProgressSummary(
        prs = emptyList(), totalVolumeAllTime = volume, volumeThisWeek = volume, volumeLastWeek = 0.0,
        volumeLastWeekToDate = 0.0, volumeThisMonth = volume, workoutsThisWeek = 0, workoutsThisMonth = 0,
        dailyVolumeLast7 = emptyMap(), weeklyVolumeThisMonth = emptyList(), monthlyVolumeAllTime = emptyList(),
        prsSetThisWeek = 0, weightHistory = emptyList(), today = LocalDate(2026, 12, 20),
    )

    @Test
    fun loadsOnFirstVisit() = runVmTest {
        val vm = ProgressViewModel(fetch = { summary(100.0) })
        assertIs<ProgressContent.Loading>(vm.uiState.value.content)
        vm.onShown()
        advanceUntilIdle()
        assertEquals(100.0, assertIs<ProgressContent.Loaded>(vm.uiState.value.content).summary.totalVolumeAllTime)
    }

    @Test
    fun firstLoadFailureShowsTheError() = runVmTest {
        val vm = ProgressViewModel(fetch = { throw IllegalStateException("offline") })
        vm.onShown()
        advanceUntilIdle()
        assertEquals("offline", assertIs<ProgressContent.Failed>(vm.uiState.value.content).message)
    }

    @Test
    fun refreshKeepsTheOldNumbersOnScreen() = runVmTest {
        val second = CompletableDeferred<ProgressSummary>()
        var calls = 0
        val vm = ProgressViewModel(fetch = { if (++calls == 1) summary(100.0) else second.await() })
        vm.onShown()
        advanceUntilIdle()

        vm.onShown()
        runCurrent()
        // No spinner while the refresh is in flight.
        assertEquals(100.0, assertIs<ProgressContent.Loaded>(vm.uiState.value.content).summary.totalVolumeAllTime)

        second.complete(summary(250.0))
        advanceUntilIdle()
        assertEquals(250.0, assertIs<ProgressContent.Loaded>(vm.uiState.value.content).summary.totalVolumeAllTime)
    }

    @Test
    fun failedRefreshKeepsTheOldNumbers() = runVmTest {
        var calls = 0
        val vm = ProgressViewModel(fetch = { if (++calls == 1) summary(100.0) else throw IllegalStateException("offline") })
        vm.onShown()
        advanceUntilIdle()
        vm.load()
        advanceUntilIdle()
        assertEquals(100.0, assertIs<ProgressContent.Loaded>(vm.uiState.value.content).summary.totalVolumeAllTime)
    }

    @Test
    fun aVisitDuringALoadDoesNotStartAnother() = runVmTest {
        val gate = CompletableDeferred<ProgressSummary>()
        var calls = 0
        val vm = ProgressViewModel(fetch = { calls++; gate.await() })
        vm.onShown()
        runCurrent()
        vm.onShown()
        runCurrent()
        assertEquals(1, calls)
        gate.complete(summary())
        advanceUntilIdle()
    }

    @Test
    fun rangeChangeNeedsNoReload() = runVmTest {
        var calls = 0
        val vm = ProgressViewModel(fetch = { calls++; summary() })
        vm.onShown()
        advanceUntilIdle()
        vm.onRangeSelected(ProgressRange.MONTH)
        advanceUntilIdle()
        assertEquals(ProgressRange.MONTH, vm.uiState.value.range)
        assertEquals(1, calls)
    }
}
