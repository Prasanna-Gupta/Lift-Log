package com.asur.gymapp.profile

import com.asur.gymapp.core.StreakRow
import com.asur.gymapp.core.UserProfileRow
import com.asur.gymapp.core.supabase
import com.asur.gymapp.notifications.fetchUnreadNotificationCount
import com.asur.gymapp.notifications.unregisterFcmToken

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** The five privacy switches, each mapped to its column and its save call. */
enum class PrivacySetting {
    WORKOUTS, DIET, CARDIO, STATUS_ROW, LEADERBOARD;

    /** Unset columns count as on, as the screen always treated them. */
    fun isOn(profile: UserProfileRow?): Boolean = when (this) {
        WORKOUTS -> profile?.feed_visible_workouts
        DIET -> profile?.feed_visible_diet
        CARDIO -> profile?.feed_visible_cardio
        STATUS_ROW -> profile?.show_in_status_row
        LEADERBOARD -> profile?.show_on_leaderboard
    } ?: true

    fun applyTo(profile: UserProfileRow, on: Boolean): UserProfileRow = when (this) {
        WORKOUTS -> profile.copy(feed_visible_workouts = on)
        DIET -> profile.copy(feed_visible_diet = on)
        CARDIO -> profile.copy(feed_visible_cardio = on)
        STATUS_ROW -> profile.copy(show_in_status_row = on)
        LEADERBOARD -> profile.copy(show_on_leaderboard = on)
    }

    suspend fun save(on: Boolean) = when (this) {
        WORKOUTS -> updateFeedVisibleWorkouts(on)
        DIET -> updateFeedVisibleDiet(on)
        CARDIO -> updateFeedVisibleCardio(on)
        STATUS_ROW -> updateShowInStatusRow(on)
        LEADERBOARD -> updateShowOnLeaderboard(on)
    }
}

/** Everything the profile tab loads, fetched together. */
data class ProfileData(
    val profile: UserProfileRow?,
    val streak: StreakRow?,
    val weightKg: Double?,
    val workoutCount: Int,
    val unreadCount: Int,
    val activeDates: Set<String>,
)

data class ProfileUiState(
    val loading: Boolean = true,
    /** The first load failed: the tab shows this with "Try again". */
    val loadError: String? = null,
    val data: ProfileData? = null,
    /** A privacy switch that didn't save, or a failed sign-out. */
    val actionError: String? = null,
)

/**
 * Holds the profile tab across rotation and tab switches.
 *
 * The six fetches used to run one after another with no error handling, so
 * the tab crashed the app offline, and each privacy switch reran all six
 * after its own save. Switches now flip straight away and only that one
 * column is written; a failed write flips the switch back.
 */
class ProfileViewModel(
    private val fetchAll: suspend () -> ProfileData = { fetchProfileData() },
    private val fetchUnread: suspend () -> Int = { fetchUnreadNotificationCount() },
    private val savePrivacy: suspend (PrivacySetting, Boolean) -> Unit = { setting, on -> setting.save(on) },
    private val signOut: suspend () -> Unit = {
        // First, while still signed in: this phone stops getting this account's pushes.
        unregisterFcmToken()
        supabase.auth.signOut()
    },
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    /**
     * Called once per visit to the tab. Streaks and counts change when a
     * workout is logged on another tab, so each visit refreshes, keeping the
     * old numbers on screen meanwhile.
     */
    fun onShown() {
        if (loadJob?.isActive == true) return
        load()
    }

    /**
     * Fetches everything. With data already on screen (after an edit or a
     * logged weight) it refreshes in place instead of showing the spinner.
     */
    fun load() {
        loadJob?.cancel()
        if (_uiState.value.data == null) {
            _uiState.update { it.copy(loading = true, loadError = null) }
        }
        loadJob = viewModelScope.launch {
            try {
                val data = fetchAll()
                _uiState.update { it.copy(loading = false, loadError = null, data = data) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    if (it.data != null) it.copy(loading = false)
                    else it.copy(loading = false, loadError = e.message ?: "Couldn't load your profile")
                }
            }
        }
    }

    fun onPrivacyChanged(setting: PrivacySetting, on: Boolean) {
        val profile = _uiState.value.data?.profile ?: return
        if (setting.isOn(profile) == on) return
        updateProfile { setting.applyTo(it, on) }
        _uiState.update { it.copy(actionError = null) }
        viewModelScope.launch {
            try {
                savePrivacy(setting, on)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateProfile { setting.applyTo(it, !on) }
                _uiState.update { it.copy(actionError = "Couldn't change that setting. ${e.message}") }
            }
        }
    }

    /** After leaving the notifications screen, where some may have been read. */
    fun refreshUnreadCount() {
        viewModelScope.launch {
            try {
                val count = fetchUnread()
                _uiState.update { state -> state.copy(data = state.data?.copy(unreadCount = count)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The badge keeps its old number; nothing worth interrupting for.
            }
        }
    }

    fun onSignOut() {
        viewModelScope.launch {
            try {
                signOut()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(actionError = "Couldn't sign out. ${e.message}") }
            }
        }
    }

    private fun updateProfile(change: (UserProfileRow) -> UserProfileRow) {
        _uiState.update { state ->
            val data = state.data ?: return@update state
            val profile = data.profile ?: return@update state
            state.copy(data = data.copy(profile = change(profile)))
        }
    }
}

/** The six profile-tab fetches, in parallel. They used to run one at a time. */
suspend fun fetchProfileData(): ProfileData = coroutineScope {
    val activeDates = async { fetchWorkoutDatesLastNDays(84) }
    val streak = async { fetchStreak() }
    val profile = async { fetchUserProfile() }
    val weight = async { fetchLatestWeightKg() }
    val workoutCount = async { fetchWorkoutCount() }
    val unread = async { fetchUnreadNotificationCount() }
    ProfileData(
        profile = profile.await(),
        streak = streak.await(),
        weightKg = weight.await(),
        workoutCount = workoutCount.await(),
        unreadCount = unread.await(),
        activeDates = activeDates.await(),
    )
}
