package com.asur.gymapp.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * Everything the notifications screen can be showing. Modelling the states as
 * one sealed type rather than separate `loading` and `list` flags means the
 * screen cannot render a combination that does not exist — in particular
 * "finished loading, but the fetch threw", which previously left the spinner
 * on screen forever because `loading` was only cleared on the success path.
 */
sealed interface NotificationsUiState {
    data object Loading : NotificationsUiState

    data class Failed(val message: String) : NotificationsUiState

    data class Loaded(val notifications: List<NotificationRow>) : NotificationsUiState {
        val hasUnread: Boolean get() = notifications.any { !it.is_read }
    }
}

/**
 * Holds the notifications screen's state across configuration changes and
 * navigation, so rotating the device no longer discards the list and refetches.
 *
 * The three data calls are constructor parameters rather than direct calls to
 * the top-level repository functions, so the state machine can be driven from
 * a test without a network or a signed-in user. Callers pass nothing.
 */
class NotificationsViewModel(
    private val fetch: suspend () -> List<NotificationRow> = { fetchNotifications() },
    private val markRead: suspend (String) -> Unit = { markNotificationRead(it) },
    private val markAllRead: suspend () -> Unit = { markAllNotificationsRead() },
) : ViewModel() {

    private val _uiState = MutableStateFlow<NotificationsUiState>(NotificationsUiState.Loading)
    val uiState: StateFlow<NotificationsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    /**
     * Called once per visit to the screen. The ViewModel outlives the screen,
     * so loading only in `init` showed the list from the first visit forever.
     * With a list already on screen this refreshes it quietly underneath.
     */
    fun onShown() {
        refresh(quiet = _uiState.value is NotificationsUiState.Loaded)
    }

    fun load() {
        refresh(quiet = false)
    }

    private fun refresh(quiet: Boolean) {
        loadJob?.cancel()
        if (!quiet) _uiState.value = NotificationsUiState.Loading
        loadJob = viewModelScope.launch {
            try {
                _uiState.value = NotificationsUiState.Loaded(fetch())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A failed quiet refresh keeps the list that's already showing.
                if (!quiet || _uiState.value !is NotificationsUiState.Loaded) {
                    _uiState.value = NotificationsUiState.Failed(e.message ?: "Couldn't load notifications")
                }
            }
        }
    }

    /**
     * Flips one notification to read. The change is applied locally first so
     * the unread dot clears immediately; the previous code refetched the whole
     * list over the network to learn one boolean it already knew.
     */
    fun onNotificationOpened(id: String) {
        val loaded = _uiState.value as? NotificationsUiState.Loaded ?: return
        if (loaded.notifications.none { it.id == id && !it.is_read }) return

        _uiState.value = loaded.copy(
            notifications = loaded.notifications.map {
                if (it.id == id) it.copy(is_read = true) else it
            }
        )
        viewModelScope.launch {
            try {
                markRead(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The local flip was a guess about what the server would do.
                // It didn't, so resync rather than leave the two disagreeing.
                load()
            }
        }
    }

    fun onMarkAllReadClicked() {
        val loaded = _uiState.value as? NotificationsUiState.Loaded ?: return
        if (!loaded.hasUnread) return

        _uiState.value = loaded.copy(
            notifications = loaded.notifications.map { it.copy(is_read = true) }
        )
        viewModelScope.launch {
            try {
                markAllRead()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                load()
            }
        }
    }
}
