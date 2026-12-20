package com.asur.gymapp.diet

import com.asur.gymapp.core.FoodDetail
import com.asur.gymapp.core.FoodSearchResult
import com.asur.gymapp.core.FoodServiceException
import com.asur.gymapp.core.getFoodPortions
import com.asur.gymapp.core.searchFood

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

data class FoodSearchUiState(
    val query: String = "",
    val searching: Boolean = false,
    /** Null until a search has finished: the screen shows the hint instead. */
    val results: List<FoodSearchResult>? = null,
    /** The query [results] are for, so "No results for" names what was searched. */
    val resultsQuery: String = "",
    val error: String? = null,
    val loadingFood: Boolean = false,
    /** Set once a result's portions have loaded: the screen shows the picker. */
    val selectedFood: FoodDetail? = null,
)

/**
 * Holds the food search across rotation, so turning the phone mid-search no
 * longer throws away the query, the results and the food being portioned.
 *
 * Only one search runs at a time. The screen used to run the debounced search
 * and the keyboard's search key as separate coroutines that nothing cancelled,
 * so pressing search sent the same request twice, and a slow response for an
 * older query could land after a newer one and replace its results.
 *
 * The ViewModel outlives a visit to the screen, so [onExit] must be called on
 * every way out, or the next visit would reopen on the last food's picker.
 */
class FoodSearchViewModel(
    private val search: suspend (String) -> List<FoodSearchResult> = { searchFood(it) },
    private val loadFood: suspend (Long) -> FoodDetail = { getFoodPortions(it) },
    private val debounceMillis: Long = 300,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FoodSearchUiState())
    val uiState: StateFlow<FoodSearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var foodJob: Job? = null

    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query) }
        if (query.isBlank()) {
            clearResults()
            return
        }
        startSearch(query, debounceMillis)
    }

    /** The keyboard's search key: skip the wait, replacing the pending search. */
    fun onSearchAction() {
        val query = _uiState.value.query
        if (query.isNotBlank()) startSearch(query, delayMillis = 0)
    }

    fun onClearQuery() {
        _uiState.update { it.copy(query = "") }
        clearResults()
    }

    private fun clearResults() {
        searchJob?.cancel()
        _uiState.update { it.copy(searching = false, results = null, resultsQuery = "", error = null) }
    }

    private fun startSearch(query: String, delayMillis: Long) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (delayMillis > 0) delay(delayMillis)
            _uiState.update { it.copy(searching = true, error = null) }
            try {
                val results = search(query)
                _uiState.update { it.copy(searching = false, results = results, resultsQuery = query) }
            } catch (e: CancellationException) {
                // Replaced by a newer search, which owns the spinner now.
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(searching = false, error = (e as? FoodServiceException)?.message ?: "Search failed. ${e.message}") }
            }
        }
    }

    fun onResultClicked(fdcId: Long) {
        // Ignore taps while a food is loading, rather than racing two loads.
        if (foodJob?.isActive == true) return
        foodJob = viewModelScope.launch {
            _uiState.update { it.copy(loadingFood = true, error = null) }
            try {
                val food = loadFood(fdcId)
                _uiState.update { it.copy(loadingFood = false, selectedFood = food) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(loadingFood = false, error = (e as? FoodServiceException)?.message ?: "Couldn't load portion data. ${e.message}")
                }
            }
        }
    }

    /** Back from the portion picker to the results. */
    fun onPortionPickerBack() {
        _uiState.update { it.copy(selectedFood = null) }
    }

    /** Leaving the search, by confirming a food or going back. */
    fun onExit() {
        searchJob?.cancel()
        foodJob?.cancel()
        _uiState.value = FoodSearchUiState()
    }
}
