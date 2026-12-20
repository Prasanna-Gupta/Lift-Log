package com.asur.gymapp.profile

import com.asur.gymapp.core.MainDispatcherTest
import com.asur.gymapp.core.UserProfileRow
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProfileViewModelTest : MainDispatcherTest() {

    private fun data(unread: Int = 0, leaderboard: Boolean = true) = ProfileData(
        profile = UserProfileRow(id = "u1", name = "Prasanna", show_on_leaderboard = leaderboard),
        streak = null, weightKg = 70.0, workoutCount = 12, unreadCount = unread, activeDates = emptySet(),
    )

    @Test
    fun firstLoadShowsDataOrError() = runVmTest {
        val ok = ProfileViewModel(fetchAll = { data() })
        assertTrue(ok.uiState.value.loading)
        ok.onShown()
        advanceUntilIdle()
        assertFalse(ok.uiState.value.loading)
        assertEquals(12, ok.uiState.value.data?.workoutCount)

        val failing = ProfileViewModel(fetchAll = { throw IllegalStateException("offline") })
        failing.onShown()
        advanceUntilIdle()
        assertEquals("offline", failing.uiState.value.loadError)
        assertNull(failing.uiState.value.data)
    }

    @Test
    fun failedRefreshKeepsTheProfile() = runVmTest {
        var calls = 0
        val vm = ProfileViewModel(fetchAll = { if (++calls == 1) data() else throw IllegalStateException("offline") })
        vm.onShown()
        advanceUntilIdle()
        vm.load()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.data)
        assertNull(vm.uiState.value.loadError)
    }

    @Test
    fun privacySwitchFlipsAtOnceAndSavesOnlyThatColumn() = runVmTest {
        val saved = mutableListOf<Pair<PrivacySetting, Boolean>>()
        val gate = CompletableDeferred<Unit>()
        val vm = ProfileViewModel(fetchAll = { data() }, savePrivacy = { s, on -> saved += s to on; gate.await() })
        vm.onShown()
        advanceUntilIdle()

        vm.onPrivacyChanged(PrivacySetting.LEADERBOARD, false)
        runCurrent()
        // Already off on screen while the save is in flight.
        assertFalse(PrivacySetting.LEADERBOARD.isOn(vm.uiState.value.data?.profile))
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf(PrivacySetting.LEADERBOARD to false), saved)
        assertFalse(PrivacySetting.LEADERBOARD.isOn(vm.uiState.value.data?.profile))
    }

    @Test
    fun failedPrivacySaveFlipsBackAndSaysSo() = runVmTest {
        val vm = ProfileViewModel(fetchAll = { data() }, savePrivacy = { _, _ -> throw IllegalStateException("offline") })
        vm.onShown()
        advanceUntilIdle()
        vm.onPrivacyChanged(PrivacySetting.LEADERBOARD, false)
        advanceUntilIdle()
        assertTrue(PrivacySetting.LEADERBOARD.isOn(vm.uiState.value.data?.profile))
        assertNotNull(vm.uiState.value.actionError)
    }

    @Test
    fun switchingToTheCurrentValueSavesNothing() = runVmTest {
        var saves = 0
        val vm = ProfileViewModel(fetchAll = { data() }, savePrivacy = { _, _ -> saves++ })
        vm.onShown()
        advanceUntilIdle()
        vm.onPrivacyChanged(PrivacySetting.LEADERBOARD, true)
        advanceUntilIdle()
        assertEquals(0, saves)
    }

    @Test
    fun unreadCountRefreshesWithoutReloadingEverything() = runVmTest {
        var loads = 0
        val vm = ProfileViewModel(fetchAll = { loads++; data(unread = 3) }, fetchUnread = { 0 })
        vm.onShown()
        advanceUntilIdle()
        vm.refreshUnreadCount()
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.data?.unreadCount)
        assertEquals(1, loads)
    }

    @Test
    fun failedSignOutIsReported() = runVmTest {
        val vm = ProfileViewModel(fetchAll = { data() }, signOut = { throw IllegalStateException("offline") })
        vm.onSignOut()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.actionError)
    }
}
