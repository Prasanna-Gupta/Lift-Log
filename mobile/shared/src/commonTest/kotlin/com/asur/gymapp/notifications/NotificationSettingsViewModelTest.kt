package com.asur.gymapp.notifications

import com.asur.gymapp.core.MainDispatcherTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NotificationSettingsViewModelTest : MainDispatcherTest() {

    private fun loaded(vm: NotificationSettingsViewModel) =
        assertIs<NotificationSettingsUiState.Loaded>(vm.uiState.value)

    @Test
    fun loadsStoredSettings() = runVmTest {
        val vm = NotificationSettingsViewModel(fetch = { NotificationPrefs(streaks = false) }, save = {})
        advanceUntilIdle()
        assertEquals(false, loaded(vm).prefs.streaks)
    }

    @Test
    fun loadFailureCanBeRetried() = runVmTest {
        var fail = true
        val vm = NotificationSettingsViewModel(
            fetch = { if (fail) throw IllegalStateException("offline") else NotificationPrefs() },
            save = {},
        )
        advanceUntilIdle()
        assertIs<NotificationSettingsUiState.Failed>(vm.uiState.value)
        fail = false
        vm.load()
        advanceUntilIdle()
        loaded(vm)
    }

    @Test
    fun aChangeShowsAtOnceAndIsSaved() = runVmTest {
        val saved = mutableListOf<NotificationPrefs>()
        val vm = NotificationSettingsViewModel(fetch = { NotificationPrefs() }, save = { saved += it })
        advanceUntilIdle()
        vm.onChange { it.copy(meal_reminder_time = "21:30:00") }
        assertEquals("21:30:00", loaded(vm).prefs.meal_reminder_time)
        advanceUntilIdle()
        assertEquals(listOf("21:30:00"), saved.map { it.meal_reminder_time })
    }

    @Test
    fun noChangeSavesNothing() = runVmTest {
        var saves = 0
        val vm = NotificationSettingsViewModel(fetch = { NotificationPrefs() }, save = { saves++ })
        advanceUntilIdle()
        vm.onChange { it.copy(streaks = true) }
        advanceUntilIdle()
        assertEquals(0, saves)
    }

    @Test
    fun quickChangesSaveOneAtATimeAndTheLastOneWins() = runVmTest {
        val firstSave = CompletableDeferred<Unit>()
        val saved = mutableListOf<Boolean>()
        var inFlight = 0
        var maxInFlight = 0
        val vm = NotificationSettingsViewModel(
            fetch = { NotificationPrefs() },
            save = {
                inFlight++
                maxInFlight = maxOf(maxInFlight, inFlight)
                saved += it.streaks
                if (saved.size == 1) firstSave.await()
                inFlight--
            },
        )
        advanceUntilIdle()
        vm.onChange { it.copy(streaks = false) }   // sent, and slow
        runCurrent()
        vm.onChange { it.copy(streaks = true) }    // waits for the first
        vm.onChange { it.copy(personal_records = false) }  // replaces the second before it's sent
        runCurrent()
        // Nothing else goes out while the first save is still running.
        assertEquals(1, saved.size)
        firstSave.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, maxInFlight)
        assertEquals(listOf(false, true), saved)
        assertEquals(true, loaded(vm).prefs.streaks)
        assertEquals(false, loaded(vm).prefs.personal_records)
    }

    @Test
    fun failedSaveRevertsToWhatIsStoredAndSaysSo() = runVmTest {
        val vm = NotificationSettingsViewModel(
            fetch = { NotificationPrefs() },
            save = { throw IllegalStateException("offline") },
        )
        advanceUntilIdle()
        vm.onChange { it.copy(leaderboard = false) }
        advanceUntilIdle()
        assertTrue(loaded(vm).prefs.leaderboard)
        assertNotNull(loaded(vm).error)
        vm.onErrorShown()
        assertNull(loaded(vm).error)
    }
}
