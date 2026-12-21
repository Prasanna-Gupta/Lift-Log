package com.asur.gymapp.diet

import com.asur.gymapp.core.DietLogRow
import com.asur.gymapp.core.UserProfileRow
import com.asur.gymapp.core.logDateForNow
import com.asur.gymapp.profile.HealthSyncSignal
import com.asur.gymapp.profile.fetchLatestWeightKg
import com.asur.gymapp.profile.fetchUserProfile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlin.coroutines.cancellation.CancellationException

/** The day's entries. Loading is its own state so the screen stops flashing "Nothing logged yet" while the fetch runs. */
sealed interface DietEntriesState {
    data object Loading : DietEntriesState

    data class Failed(val message: String) : DietEntriesState

    data class Loaded(val entries: List<DietLogRow>) : DietEntriesState
}

data class DietLogUiState(
    /** The log date the entries belong to, after the 04:00 rollover. */
    val date: String,
    val entries: DietEntriesState = DietEntriesState.Loading,
    /** Null until the profile and weight have loaded. */
    val targets: DietTargets? = null,
    val caloriesBurned: Int = 0,
    /** A failed add or delete. Cleared by the next action. */
    val actionError: String? = null,
) {
    val loadedEntries: List<DietLogRow>
        get() = (entries as? DietEntriesState.Loaded)?.entries.orEmpty()

    val totals: DietTotals get() = DietTotals.of(loadedEntries)
}

/**
 * Holds the diet log's state across rotation and navigation.
 *
 * The date is pinned when the day loads, rather than recomputed on every
 * recomposition as the screen used to. Before, leaving the app open past 04:00
 * moved the header to the new day while the list still showed the old one, and
 * the next entry was filed under a day the screen wasn't showing.
 * [onResumed] reloads when the day has rolled over.
 *
 * Data calls are constructor parameters with defaults, as in
 * [NotificationsViewModel], so this can be driven from a test. Callers pass
 * nothing.
 */
class DietLogViewModel(
    private val today: () -> String = { logDateForNow() },
    private val fetchEntries: suspend (String) -> List<DietLogRow> = { fetchDietEntries(it) },
    private val insertEntry: suspend (String, NewDietEntry) -> DietLogRow = { d, e -> insertDietEntry(d, e) },
    private val deleteEntry: suspend (String) -> Unit = { deleteDietEntry(it) },
    private val fetchBurned: suspend (String) -> Int = { fetchCaloriesBurned(it) },
    private val fetchProfile: suspend () -> UserProfileRow? = { fetchUserProfile() },
    private val fetchWeightKg: suspend () -> Double? = { fetchLatestWeightKg() },
    private val healthSynced: Flow<Unit> = HealthSyncSignal.synced,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DietLogUiState(date = today()))
    val uiState: StateFlow<DietLogUiState> = _uiState.asStateFlow()

    private var dayJob: Job? = null

    init {
        loadDay()
        loadTargets()
        // A Health Connect sync that finishes after the day loaded brings new
        // burned calories: refresh just the badge.
        viewModelScope.launch { healthSynced.collect { refreshBurned() } }
    }

    private suspend fun refreshBurned() {
        val date = _uiState.value.date
        val burned = try {
            fetchBurned(date)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return
        }
        _uiState.update { if (it.date == date) it.copy(caloriesBurned = burned) else it }
    }

    /** Called when the screen comes back to the foreground. */
    fun onResumed() {
        if (today() != _uiState.value.date) loadDay()
    }

    fun retry() {
        loadDay()
        if (_uiState.value.targets !is DietTargets.Ready) loadTargets()
    }

    /**
     * Entries and calories burned, fetched together. They used to run one
     * after the other, with the targets in between.
     */
    private fun loadDay() {
        val date = today()
        dayJob?.cancel()
        _uiState.update { it.copy(date = date, entries = DietEntriesState.Loading, caloriesBurned = 0) }
        dayJob = viewModelScope.launch {
            coroutineScope {
                val burned = async {
                    // Optional decoration on the card: a failure here hides the
                    // badge rather than failing the screen, as before.
                    try {
                        fetchBurned(date)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        0
                    }
                }
                val entries = try {
                    DietEntriesState.Loaded(fetchEntries(date))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    DietEntriesState.Failed(e.message ?: "Couldn't load today's entries")
                }
                _uiState.update { it.copy(entries = entries, caloriesBurned = burned.await()) }
            }
        }
    }

    private fun loadTargets() {
        viewModelScope.launch {
            val targets = try {
                dietTargetsFor(fetchProfile(), fetchWeightKg(), LocalDate.parse(_uiState.value.date))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                DietTargets.Unavailable("Couldn't load your targets.")
            }
            _uiState.update { it.copy(targets = targets) }
        }
    }

    fun onFoodSelected(entry: NewDietEntry) {
        // If the day rolled over while the search screen was open, file the
        // entry under the new day and move the screen there with it.
        val date = today()
        val dayRolledOver = date != _uiState.value.date
        _uiState.update { it.copy(actionError = null) }

        viewModelScope.launch {
            try {
                val row = insertEntry(date, entry)
                if (dayRolledOver) {
                    loadDay()
                    return@launch
                }
                // Append the stored row instead of refetching the whole day.
                _uiState.update { state ->
                    val loaded = state.entries as? DietEntriesState.Loaded
                    if (state.date == date && loaded != null && loaded.entries.none { it.id == row.id }) {
                        state.copy(entries = loaded.copy(entries = loaded.entries + row))
                    } else {
                        state
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(actionError = "Couldn't save that entry. ${e.message}") }
            }
        }
    }

    /**
     * Removes the entry from the list straight away. The delete used to run
     * with no error handling at all, so a failed request crashed the app.
     */
    fun onDeleteConfirmed(entry: DietLogRow) {
        val loaded = _uiState.value.entries as? DietEntriesState.Loaded ?: return
        _uiState.update {
            it.copy(
                entries = loaded.copy(entries = loaded.entries.filterNot { e -> e.id == entry.id }),
                actionError = null,
            )
        }
        viewModelScope.launch {
            try {
                deleteEntry(entry.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(actionError = "Couldn't delete that entry. ${e.message}") }
                // The local removal was a guess about what the server would do.
                loadDay()
            }
        }
    }
}
