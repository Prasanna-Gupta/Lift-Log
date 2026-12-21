package com.asur.gymapp.feed

import com.asur.gymapp.core.MainDispatcherTest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeFeedHealthRefreshTest : MainDispatcherTest() {

    private fun vm(synced: MutableSharedFlow<Unit>, requests: MutableList<String>) = HomeFeedViewModel(
        fetchGroups = { listOf(GroupRow(id = "g1", name = "G", invite_code = "C", created_by = "u1", created_at = "")) },
        savedGroupId = { null },
        saveGroupId = {},
        fetchFeed = { id -> requests += id; FeedContent(emptyList(), emptyList()) },
        fetchBoard = { emptyList() },
        removeGroup = { _, _ -> },
        healthSynced = synced,
    )

    @Test
    fun aHealthSyncRefetchesTheOpenFeed() = runVmTest {
        val synced = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val requests = mutableListOf<String>()
        val vm = vm(synced, requests)
        vm.onShown()
        advanceUntilIdle()
        assertEquals(listOf("g1"), requests)

        synced.emit(Unit)
        advanceUntilIdle()
        assertEquals(listOf("g1", "g1"), requests)
    }

    @Test
    fun aSyncBeforeTheFeedLoadedDoesNothingExtra() = runVmTest {
        val synced = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val requests = mutableListOf<String>()
        vm(synced, requests)
        advanceUntilIdle()
        synced.emit(Unit)
        advanceUntilIdle()
        assertEquals(emptyList(), requests)
    }
}
