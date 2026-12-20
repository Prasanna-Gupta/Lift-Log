package com.asur.gymapp.notifications

import com.asur.gymapp.core.MainDispatcherTest
import kotlinx.coroutines.test.advanceUntilIdle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class NotificationsViewModelTest : MainDispatcherTest() {

    private fun row(id: String, read: Boolean = false) = NotificationRow(
        id = id, type = "new_pr", title = "New PR", body = "80 kg", is_read = read, created_at = "2026-12-20T12:00:00Z"
    )

    @Test
    fun loadsTheList() = runVmTest {
        val vm = NotificationsViewModel(fetch = { listOf(row("a"), row("b", read = true)) })
        vm.onShown()
        advanceUntilIdle()
        val loaded = assertIs<NotificationsUiState.Loaded>(vm.uiState.value)
        assertEquals(2, loaded.notifications.size)
        assertTrue(loaded.hasUnread)
    }

    @Test
    fun failureShowsErrorAndRetryRecovers() = runVmTest {
        var fail = true
        val vm = NotificationsViewModel(fetch = { if (fail) throw IllegalStateException("offline") else listOf(row("a")) })
        vm.onShown()
        advanceUntilIdle()
        assertIs<NotificationsUiState.Failed>(vm.uiState.value)
        fail = false
        vm.load()
        advanceUntilIdle()
        assertIs<NotificationsUiState.Loaded>(vm.uiState.value)
    }

    @Test
    fun failedQuietRefreshKeepsTheList() = runVmTest {
        var calls = 0
        val vm = NotificationsViewModel(fetch = { if (++calls == 1) listOf(row("a")) else throw IllegalStateException("offline") })
        vm.onShown()
        advanceUntilIdle()
        vm.onShown()
        advanceUntilIdle()
        assertEquals(1, assertIs<NotificationsUiState.Loaded>(vm.uiState.value).notifications.size)
    }

    @Test
    fun openingMarksOneReadLocallyAndOnTheServer() = runVmTest {
        val marked = mutableListOf<String>()
        val vm = NotificationsViewModel(fetch = { listOf(row("a"), row("b")) }, markRead = { marked += it })
        vm.onShown()
        advanceUntilIdle()
        vm.onNotificationOpened("a")
        val rows = assertIs<NotificationsUiState.Loaded>(vm.uiState.value).notifications
        assertTrue(rows.first { it.id == "a" }.is_read)
        assertFalse(rows.first { it.id == "b" }.is_read)
        advanceUntilIdle()
        assertEquals(listOf("a"), marked)
    }

    @Test
    fun openingAReadOneSendsNothing() = runVmTest {
        val marked = mutableListOf<String>()
        val vm = NotificationsViewModel(fetch = { listOf(row("a", read = true)) }, markRead = { marked += it })
        vm.onShown()
        advanceUntilIdle()
        vm.onNotificationOpened("a")
        advanceUntilIdle()
        assertTrue(marked.isEmpty())
    }

    @Test
    fun failedMarkReadResyncsFromTheServer() = runVmTest {
        var fetches = 0
        val vm = NotificationsViewModel(
            fetch = { fetches++; listOf(row("a")) },
            markRead = { throw IllegalStateException("offline") },
        )
        vm.onShown()
        advanceUntilIdle()
        vm.onNotificationOpened("a")
        advanceUntilIdle()
        assertEquals(2, fetches)
        // The server still says unread, and now the screen does too.
        assertFalse(assertIs<NotificationsUiState.Loaded>(vm.uiState.value).notifications.single().is_read)
    }

    @Test
    fun markAllRead() = runVmTest {
        var calls = 0
        val vm = NotificationsViewModel(fetch = { listOf(row("a"), row("b")) }, markAllRead = { calls++ })
        vm.onShown()
        advanceUntilIdle()
        vm.onMarkAllReadClicked()
        advanceUntilIdle()
        assertFalse(assertIs<NotificationsUiState.Loaded>(vm.uiState.value).hasUnread)
        assertEquals(1, calls)
        vm.onMarkAllReadClicked()
        advanceUntilIdle()
        assertEquals(1, calls)
    }
}
