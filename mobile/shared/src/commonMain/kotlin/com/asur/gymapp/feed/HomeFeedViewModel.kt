package com.asur.gymapp.feed

import com.asur.gymapp.core.FeedItem
import com.asur.gymapp.core.UserProfileRow
import com.asur.gymapp.core.supabase

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import com.asur.gymapp.profile.HealthSyncSignal
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

enum class HomeTab { FEED, LEADERBOARD }

/** A run of consecutive feed items by the same person, shown as one card. */
data class FeedGroup(val userId: String, val userName: String, val avatarUrl: String?, val entries: List<FeedItem>)

fun groupConsecutive(items: List<FeedItem>): List<FeedGroup> {
    val groups = mutableListOf<FeedGroup>()
    for (item in items) {
        val last = groups.lastOrNull()
        if (last != null && last.userId == item.user_id) {
            groups[groups.lastIndex] = last.copy(entries = last.entries + item)
        } else {
            groups.add(FeedGroup(item.user_id, item.user_name, item.avatar_url, listOf(item)))
        }
    }
    return groups
}

/**
 * Which group to show: keep the current one if it still exists, else the one
 * saved from last time, else the first. Null only with no groups at all.
 */
fun chooseGroup(groups: List<GroupRow>, currentId: String?, savedId: String?): String? = when {
    groups.any { it.id == currentId } -> currentId
    groups.any { it.id == savedId } -> savedId
    else -> groups.firstOrNull()?.id
}

data class FeedContent(
    val groups: List<FeedGroup>,
    val status: List<Pair<UserProfileRow, Boolean>>,
)

data class HomeFeedUiState(
    val loadingGroups: Boolean = true,
    val groups: List<GroupRow> = emptyList(),
    val selectedGroupId: String? = null,
    val tab: HomeTab = HomeTab.FEED,
    /** Null until the selected group's feed has loaded once. */
    val feed: FeedContent? = null,
    val leaderboard: List<LeaderboardEntry>? = null,
    /** Pull-to-refresh in progress: the list stays on screen. */
    val refreshing: Boolean = false,
    val error: String? = null,
)

/**
 * Holds the home tab across rotation and tab switches.
 *
 * Every load goes through one job per kind, cancelled when the group or tab
 * changes. A pull-to-refresh used to run in its own coroutine that nothing
 * cancelled, so switching groups mid-refresh could fill the new group's feed
 * with the old group's posts.
 */
class HomeFeedViewModel(
    private val fetchGroups: suspend () -> List<GroupRow> = { fetchMyGroups() },
    private val savedGroupId: () -> String? = { GroupPrefs.getLastSelectedGroupId() },
    private val saveGroupId: (String) -> Unit = { GroupPrefs.setLastSelectedGroupId(it) },
    private val fetchFeed: suspend (String) -> FeedContent = { fetchFeedContent(it) },
    private val fetchBoard: suspend (String) -> List<LeaderboardEntry> = { fetchLeaderboard(it) },
    private val removeGroup: suspend (GroupRow, Boolean) -> Unit = { group, isCreator ->
        if (isCreator) deleteGroup(group.id) else leaveGroup(group.id)
    },
    private val healthSynced: Flow<Unit> = HealthSyncSignal.synced,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeFeedUiState())
    val uiState: StateFlow<HomeFeedUiState> = _uiState.asStateFlow()

    private var groupsJob: Job? = null
    private var contentJob: Job? = null

    init {
        // Steps and band workouts land in the feed when a Health Connect sync
        // finishes, often just after the feed loaded: refresh it quietly.
        viewModelScope.launch {
            healthSynced.collect {
                val state = _uiState.value
                if (state.tab == HomeTab.FEED && state.feed != null) loadContent(refresh = true)
            }
        }
    }

    /** Called once per visit to the tab. */
    fun onShown() {
        loadGroups()
    }

    /**
     * Loads the groups, then the selected group's content. With groups already
     * on screen this refreshes quietly instead of showing the spinner.
     */
    fun loadGroups(thenSelect: String? = null) {
        groupsJob?.cancel()
        if (_uiState.value.groups.isEmpty()) {
            _uiState.update { it.copy(loadingGroups = true, error = null) }
        }
        groupsJob = viewModelScope.launch {
            try {
                val groups = fetchGroups()
                val selected = chooseGroup(groups, thenSelect ?: _uiState.value.selectedGroupId, savedGroupId())
                val changed = selected != _uiState.value.selectedGroupId
                _uiState.update {
                    it.copy(
                        loadingGroups = false,
                        groups = groups,
                        selectedGroupId = selected,
                        feed = if (changed) null else it.feed,
                        leaderboard = if (changed) null else it.leaderboard,
                        error = null,
                    )
                }
                selected?.let { if (thenSelect != null) saveGroupId(it) }
                loadContent(refresh = !changed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Uncaught before: Home is the first tab, so opening the app
                // offline crashed it here.
                _uiState.update { it.copy(loadingGroups = false, error = "Couldn't load your groups. ${e.message}") }
            }
        }
    }

    fun onGroupSelected(id: String) {
        if (id == _uiState.value.selectedGroupId) return
        saveGroupId(id)
        _uiState.update { it.copy(selectedGroupId = id, feed = null, leaderboard = null, error = null) }
        loadContent(refresh = false)
    }

    fun onTabSelected(tab: HomeTab) {
        if (tab == _uiState.value.tab) return
        _uiState.update { it.copy(tab = tab, error = null) }
        // Keep what's already loaded on screen and refresh it underneath.
        loadContent(refresh = currentContentLoaded())
    }

    /**
     * From a leaderboard notification: shows the leaderboard of [groupId]
     * (the group it's about), or of the current group when that's unknown.
     */
    fun openLeaderboard(groupId: String?) {
        _uiState.update { it.copy(tab = HomeTab.LEADERBOARD, error = null) }
        val state = _uiState.value
        when {
            groupId == null || groupId == state.selectedGroupId -> loadContent(refresh = currentContentLoaded())
            state.groups.any { it.id == groupId } -> onGroupSelected(groupId)
            // Groups not loaded yet (the app was just opened by the tap), or
            // just joined: load them and pick this one.
            else -> loadGroups(thenSelect = groupId)
        }
    }

    fun onPullToRefresh() {
        _uiState.update { it.copy(refreshing = true) }
        loadContent(refresh = true)
    }

    private fun currentContentLoaded(): Boolean = with(_uiState.value) {
        if (tab == HomeTab.FEED) feed != null else leaderboard != null
    }

    /**
     * [refresh] keeps the current list visible. The leaderboard used to swap
     * itself for a spinner on pull-to-refresh, taking the refresh indicator
     * with it.
     */
    private fun loadContent(refresh: Boolean) {
        val state = _uiState.value
        val groupId = state.selectedGroupId ?: run {
            _uiState.update { it.copy(refreshing = false) }
            return
        }
        val tab = state.tab
        contentJob?.cancel()
        if (!refresh) {
            _uiState.update { if (tab == HomeTab.FEED) it.copy(feed = null) else it.copy(leaderboard = null) }
        }
        contentJob = viewModelScope.launch {
            try {
                when (tab) {
                    HomeTab.FEED -> {
                        val feed = fetchFeed(groupId)
                        _uiState.update { it.copy(feed = feed, refreshing = false, error = null) }
                    }
                    HomeTab.LEADERBOARD -> {
                        val board = fetchBoard(groupId)
                        _uiState.update { it.copy(leaderboard = board, refreshing = false, error = null) }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val what = if (tab == HomeTab.FEED) "the feed" else "the leaderboard"
                _uiState.update {
                    it.copy(
                        refreshing = false,
                        error = "Couldn't load $what. ${e.message}",
                        // Show the empty state rather than a spinner forever.
                        feed = if (tab == HomeTab.FEED) it.feed ?: FeedContent(emptyList(), emptyList()) else it.feed,
                        leaderboard = if (tab == HomeTab.LEADERBOARD) it.leaderboard ?: emptyList() else it.leaderboard,
                    )
                }
            }
        }
    }

    /** A group was created or joined in the sheet. */
    fun onGroupReady(group: GroupRow) {
        loadGroups(thenSelect = group.id)
    }

    fun onRemoveGroup(group: GroupRow, isCreator: Boolean) {
        viewModelScope.launch {
            try {
                removeGroup(group, isCreator)
                loadGroups()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(error = "Couldn't ${if (isCreator) "delete" else "leave"} the group. ${e.message}")
                }
            }
        }
    }
}

/**
 * The last three days of the group's activity, and who has logged today. The
 * two don't depend on each other, so they load together; the screen used to
 * fetch them one after the other.
 */
suspend fun fetchFeedContent(groupId: String): FeedContent = coroutineScope {
    val status = async { fetchGroupStatus(groupId) }
    val memberIds = fetchGroupMemberIds(groupId)
    val since = (Clock.System.now() - 72.hours).toString()
    val items = if (memberIds.isEmpty()) emptyList() else {
        supabase.postgrest.from("feed_items")
            .select {
                filter {
                    isIn("user_id", memberIds)
                    gte("created_at", since)
                }
                order("created_at", Order.DESCENDING)
                limit(50)
            }
            .decodeList<FeedItem>()
    }
    FeedContent(groups = groupConsecutive(items), status = status.await())
}
