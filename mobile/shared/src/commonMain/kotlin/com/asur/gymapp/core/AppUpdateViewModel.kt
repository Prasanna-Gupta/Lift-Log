package com.asur.gymapp.core

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

private const val DISMISSED_KEY = "update_dismissed_version"

/**
 * Checks once for a newer APK when the app shell opens. A failed check stays
 * silent: it's a nice-to-have, and the next launch tries again. Closing the
 * banner hides that version for good; a later version shows it again.
 */
class AppUpdateViewModel(
    private val currentVersion: () -> String = { appVersionName() },
    private val fetchLatest: suspend () -> AppRelease? = { fetchLatestRelease() },
    private val dismissedVersion: () -> String? = { LocalPrefs.getString(DISMISSED_KEY) },
    private val saveDismissed: (String) -> Unit = { LocalPrefs.putString(DISMISSED_KEY, it) },
) : ViewModel() {

    private val _available = MutableStateFlow<AppRelease?>(null)
    /** The release to offer, or null when the app is up to date. */
    val available: StateFlow<AppRelease?> = _available.asStateFlow()

    init {
        viewModelScope.launch {
            val latest = try {
                fetchLatest()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            } ?: return@launch
            if (isNewerVersion(latest.versionName, currentVersion()) && dismissedVersion() != latest.versionName) {
                _available.value = latest
            }
        }
    }

    fun dismiss() {
        val release = _available.value ?: return
        saveDismissed(release.versionName)
        _available.value = null
    }
}
