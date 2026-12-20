package com.asur.gymapp.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

sealed interface NotificationSettingsUiState {
    data object Loading : NotificationSettingsUiState
    data class Failed(val message: String) : NotificationSettingsUiState
    /** [error] is a failed save; the switches show what's really stored again. */
    data class Loaded(val prefs: NotificationPrefs, val error: String? = null) : NotificationSettingsUiState
}

/**
 * Notification settings. Each change shows at once and is saved straight
 * away; there's no Save button. Saves run one after another, so a quick
 * on-off-on can't land out of order.
 */
class NotificationSettingsViewModel(
    private val fetch: suspend () -> NotificationPrefs = { fetchNotificationPrefs() },
    private val save: suspend (NotificationPrefs) -> Unit = { saveNotificationPrefs(it) },
) : ViewModel() {

    private val _uiState = MutableStateFlow<NotificationSettingsUiState>(NotificationSettingsUiState.Loading)
    val uiState: StateFlow<NotificationSettingsUiState> = _uiState.asStateFlow()

    /** What the server last confirmed, to fall back to when a save fails. */
    private var saved: NotificationPrefs? = null
    private var saveJob: Job? = null

    init {
        load()
    }

    fun load() {
        _uiState.value = NotificationSettingsUiState.Loading
        viewModelScope.launch {
            try {
                val prefs = fetch()
                saved = prefs
                _uiState.value = NotificationSettingsUiState.Loaded(prefs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = NotificationSettingsUiState.Failed(e.message ?: "Couldn't load your settings")
            }
        }
    }

    fun onChange(transform: (NotificationPrefs) -> NotificationPrefs) {
        val loaded = _uiState.value as? NotificationSettingsUiState.Loaded ?: return
        val next = transform(loaded.prefs)
        if (next == loaded.prefs) return
        _uiState.value = NotificationSettingsUiState.Loaded(next)

        val previous = saveJob
        saveJob = viewModelScope.launch {
            previous?.join()
            // A newer change has already replaced this one on screen; that
            // change's own save will send it.
            val current = (_uiState.value as? NotificationSettingsUiState.Loaded)?.prefs
            if (current != next) return@launch
            try {
                save(next)
                saved = next
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val fallback = saved ?: return@launch
                _uiState.update {
                    NotificationSettingsUiState.Loaded(fallback, error = "Couldn't save that change. Check your connection.")
                }
            }
        }
    }

    fun onErrorShown() {
        _uiState.update { if (it is NotificationSettingsUiState.Loaded) it.copy(error = null) else it }
    }
}
