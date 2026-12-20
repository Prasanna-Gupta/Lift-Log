package com.asur.gymapp.feed

import com.asur.gymapp.core.MainDispatcherTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HomeFeedViewModelTest : MainDispatcherTest() {

    private fun group(id: String) = GroupRow(id = id, name = "Group $id", invite_code = "C$id", created_by = "u1", created_at = "")

    /** The feed's only content is which group it was fetched for, enough to tell them apart. */
    private fun feedFor(groupId: String) = FeedContent(
        groups = listOf(FeedGroup(groupId, groupId, null, emptyList())),
        status = emptyList(),
    )

    private fun FeedContent?.groupId() = this?.groups?.firstOrNull()?.userId

    private inner class Fake {
        var groups = mutableListOf(group("g1"), group("g2"))
        var saved: String? = null
        var feedRequests = mutableListOf<String>()
        var boardRequests = mutableListOf<String>()
        var failFeed = false

        fun vm(
            fetchFeed: suspend (String) -> FeedContent = { id ->
                feedRequests += id
                if (failFeed) throw IllegalStateException("offline")
                feedFor(id)
            },
        ) = HomeFeedViewModel(
            fetchGroups = { groups.toList() },
            savedGroupId = { saved },
            saveGroupId = { saved = it },
            fetchFeed = fetchFeed,
            fetchBoard = { id -> boardRequests += id; listOf(LeaderboardEntry(user_id = "u1", name = id, workouts_this_week = 3)) },
            removeGroup = { g, _ -> groups.removeAll { it.id == g.id } },
        )
    }

    @Test
    fun firstVisitOpensTheSavedGroup() = runVmTest {
        val fake = Fake().apply { saved = "g2" }
        val vm = fake.vm()
        vm.onShown()
        advanceUntilIdle()
        val state = vm.uiState.value
        assertFalse(state.loadingGroups)
        assertEquals("g2", state.selectedGroupId)
        assertEquals("g2", state.feed.groupId())
    }

    @Test
    fun withoutASavedGroupTheFirstIsOpened() = runVmTest {
        val vm = Fake().vm()
        vm.onShown()
        advanceUntilIdle()
        assertEquals("g1", vm.uiState.value.selectedGroupId)
    }

    @Test
    fun noGroupsMeansNothingToLoad() = runVmTest {
        val fake = Fake().apply { groups.clear() }
        val vm = fake.vm()
        vm.onShown()
        advanceUntilIdle()
        assertNull(vm.uiState.value.selectedGroupId)
        assertFalse(vm.uiState.value.loadingGroups)
        assertTrue(fake.feedRequests.isEmpty())
    }

    @Test
    fun switchingGroupsSavesTheChoiceAndIgnoresTheOldGroupsLateFeed() = runVmTest {
        val slowG1 = CompletableDeferred<FeedContent>()
        val fake = Fake()
        val vm = fake.vm(fetchFeed = { id -> if (id == "g1") slowG1.await() else feedFor(id) })
        vm.onShown()
        runCurrent()
        vm.onGroupSelected("g2")
        slowG1.complete(feedFor("g1"))
        advanceUntilIdle()
        assertEquals("g2", fake.saved)
        assertEquals("g2", vm.uiState.value.feed.groupId())
    }

    @Test
    fun leaderboardTabLoadsTheBoard() = runVmTest {
        val fake = Fake()
        val vm = fake.vm()
        vm.onShown()
        advanceUntilIdle()
        vm.onTabSelected(HomeTab.LEADERBOARD)
        advanceUntilIdle()
        assertEquals(HomeTab.LEADERBOARD, vm.uiState.value.tab)
        assertEquals(listOf("g1"), fake.boardRequests)
        assertEquals(1, vm.uiState.value.leaderboard?.size)
    }

    @Test
    fun leaderboardNotificationOpensThatGroupsBoard() = runVmTest {
        val fake = Fake()
        val vm = fake.vm()
        vm.onShown()
        advanceUntilIdle()
        vm.openLeaderboard("g2")
        advanceUntilIdle()
        assertEquals(HomeTab.LEADERBOARD, vm.uiState.value.tab)
        assertEquals("g2", vm.uiState.value.selectedGroupId)
        assertEquals("g2", fake.boardRequests.last())
    }

    @Test
    fun leaderboardNotificationWorksBeforeGroupsHaveLoaded() = runVmTest {
        // The tap opened the app: Home's first load and the tap arrive together.
        val fake = Fake()
        val vm = fake.vm()
        vm.onShown()
        vm.openLeaderboard("g2")
        advanceUntilIdle()
        assertEquals(HomeTab.LEADERBOARD, vm.uiState.value.tab)
        assertEquals("g2", vm.uiState.value.selectedGroupId)
        assertNotNull(vm.uiState.value.leaderboard)
    }

    @Test
    fun leaderboardNotificationForAGroupYouLeftShowsYourCurrentGroup() = runVmTest {
        val fake = Fake()
        val vm = fake.vm()
        vm.onShown()
        advanceUntilIdle()
        vm.openLeaderboard("gone")
        advanceUntilIdle()
        assertEquals("g1", vm.uiState.value.selectedGroupId)
        assertEquals(HomeTab.LEADERBOARD, vm.uiState.value.tab)
    }

    @Test
    fun pullToRefreshKeepsTheFeedAndEndsTheSpinner() = runVmTest {
        val gate = CompletableDeferred<FeedContent>()
        var calls = 0
        val vm = Fake().vm(fetchFeed = { id -> if (++calls == 1) feedFor(id) else gate.await() })
        vm.onShown()
        advanceUntilIdle()
        vm.onPullToRefresh()
        runCurrent()
        assertTrue(vm.uiState.value.refreshing)
        assertEquals("g1", vm.uiState.value.feed.groupId())
        gate.complete(feedFor("g1"))
        advanceUntilIdle()
        assertFalse(vm.uiState.value.refreshing)
    }

    @Test
    fun failedFeedShowsAnErrorNotASpinnerForever() = runVmTest {
        val fake = Fake().apply { failFeed = true }
        val vm = fake.vm()
        vm.onShown()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.feed)
        assertNotNull(vm.uiState.value.error)
    }

    @Test
    fun failedGroupsLoadSaysSo() = runVmTest {
        val vm = HomeFeedViewModel(
            fetchGroups = { throw IllegalStateException("offline") },
            savedGroupId = { null }, saveGroupId = {},
            fetchFeed = { feedFor(it) }, fetchBoard = { emptyList() }, removeGroup = { _, _ -> },
        )
        vm.onShown()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.loadingGroups)
        assertNotNull(vm.uiState.value.error)
    }

    @Test
    fun leavingTheOpenGroupMovesToAnother() = runVmTest {
        val fake = Fake()
        val vm = fake.vm()
        vm.onShown()
        advanceUntilIdle()
        vm.onRemoveGroup(group("g1"), isCreator = false)
        advanceUntilIdle()
        assertEquals(listOf("g2"), vm.uiState.value.groups.map { it.id })
        assertEquals("g2", vm.uiState.value.selectedGroupId)
    }

    @Test
    fun failedLeaveKeepsTheGroupAndSaysSo() = runVmTest {
        val vm = HomeFeedViewModel(
            fetchGroups = { listOf(group("g1")) }, savedGroupId = { null }, saveGroupId = {},
            fetchFeed = { feedFor(it) }, fetchBoard = { emptyList() },
            removeGroup = { _, _ -> throw IllegalStateException("offline") },
        )
        vm.onShown()
        advanceUntilIdle()
        vm.onRemoveGroup(group("g1"), isCreator = true)
        advanceUntilIdle()
        assertEquals(listOf("g1"), vm.uiState.value.groups.map { it.id })
        assertTrue(vm.uiState.value.error!!.contains("delete"))
    }

    @Test
    fun aNewGroupIsOpenedOnceCreated() = runVmTest {
        val fake = Fake()
        val vm = fake.vm()
        vm.onShown()
        advanceUntilIdle()
        fake.groups += group("g3")
        vm.onGroupReady(group("g3"))
        advanceUntilIdle()
        assertEquals("g3", vm.uiState.value.selectedGroupId)
        assertEquals("g3", fake.saved)
    }
}
