package com.asur.gymapp.progress

import com.asur.gymapp.core.ProgressPhotoRow
import com.asur.gymapp.profile.PhotoUrlLifetime
import com.asur.gymapp.profile.deleteProgressPhoto
import com.asur.gymapp.profile.fetchProgressPhotos
import com.asur.gymapp.profile.getPhotoUrls
import com.asur.gymapp.profile.uploadProgressPhoto

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

data class ProgressPhotosUiState(
    val loading: Boolean = true,
    /** The first load failed: the screen shows this with "Try again". */
    val loadError: String? = null,
    val photos: List<ProgressPhotoRow> = emptyList(),
    /** [photos] grouped for the timeline, kept in step by [withPhotos]. */
    val months: List<PhotoMonth> = emptyList(),
    /** Signed image URLs keyed by storage path. */
    val urls: Map<String, String> = emptyMap(),
    val weightHistory: List<Pair<LocalDate, Double>> = emptyList(),
    val uploading: Boolean = false,
    /** A failed upload or delete. Cleared by the next one. */
    val actionError: String? = null,
) {
    fun withPhotos(photos: List<ProgressPhotoRow>) =
        copy(photos = photos, months = groupPhotosByMonth(photos))

    fun urlFor(photo: ProgressPhotoRow): String? = urls[photo.storage_path]
}

/**
 * Holds the progress photos across rotation and between visits.
 *
 * Because the state now outlives a visit, the signed URLs can outlive their
 * one-hour validity. [onShown] signs them again once they are close to
 * expiring; otherwise returning to the screen costs no requests at all, where
 * it used to refetch everything and sign every photo one request at a time.
 */
class ProgressPhotosViewModel(
    private val fetchPhotos: suspend () -> List<ProgressPhotoRow> = { fetchProgressPhotos() },
    private val signUrls: suspend (Collection<String>) -> Map<String, String> = { getPhotoUrls(it) },
    private val fetchWeights: suspend () -> List<Pair<LocalDate, Double>> = { fetchWeightHistory() },
    private val upload: suspend (ByteArray, String) -> ProgressPhotoRow = { b, e -> uploadProgressPhoto(b, e) },
    private val delete: suspend (ProgressPhotoRow) -> Unit = { deleteProgressPhoto(it.id, it.storage_path) },
    private val timeSource: TimeSource = TimeSource.Monotonic,
    /** Re-sign when this little validity is left, so no image fails mid-visit. */
    private val resignMargin: Duration = 10.minutes,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProgressPhotosUiState())
    val uiState: StateFlow<ProgressPhotosUiState> = _uiState.asStateFlow()

    private var signedAt: TimeMark? = null

    init {
        load()
    }

    fun load() {
        _uiState.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            try {
                coroutineScope {
                    // Weights don't depend on the photos, so fetch them alongside.
                    val weights = async { fetchWeights() }
                    val photos = fetchPhotos()
                    val urls = signUrls(photos.map { it.storage_path })
                    signedAt = timeSource.markNow()
                    _uiState.update {
                        it.withPhotos(photos).copy(
                            loading = false,
                            urls = urls,
                            weightHistory = weights.await(),
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // This used to be uncaught, which crashed the app offline.
                _uiState.update { it.copy(loading = false, loadError = e.message ?: "Couldn't load your photos") }
            }
        }
    }

    /** Called each time the screen is opened. */
    fun onShown() {
        val state = _uiState.value
        if (state.loading) return
        if (state.loadError != null) {
            load()
            return
        }
        val mark = signedAt ?: return
        if (mark.elapsedNow() >= PhotoUrlLifetime - resignMargin) resignUrls()
    }

    private fun resignUrls() {
        viewModelScope.launch {
            try {
                val urls = signUrls(_uiState.value.photos.map { it.storage_path })
                signedAt = timeSource.markNow()
                _uiState.update { it.copy(urls = urls) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Keep the old URLs: Coil may still have the images cached,
                // and the next visit tries again.
            }
        }
    }

    fun onPhotoPicked(bytes: ByteArray, extension: String) {
        if (_uiState.value.uploading) return
        _uiState.update { it.copy(uploading = true, actionError = null) }
        viewModelScope.launch {
            try {
                val row = upload(bytes, extension)
                // Sign just the new photo instead of reloading the timeline.
                val url = try {
                    signUrls(listOf(row.storage_path))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emptyMap()
                }
                _uiState.update {
                    it.withPhotos(it.photos + row).copy(uploading = false, urls = it.urls + url)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(uploading = false, actionError = "Couldn't upload that photo. ${e.message}") }
            }
        }
    }

    /**
     * Takes the photo off the timeline straight away. The delete used to run
     * with no error handling, so a failed request crashed the app.
     */
    fun onDeleteConfirmed(photo: ProgressPhotoRow) {
        _uiState.update { state ->
            state.withPhotos(state.photos.filterNot { it.id == photo.id }).copy(actionError = null)
        }
        viewModelScope.launch {
            try {
                delete(photo)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(actionError = "Couldn't delete that photo. ${e.message}") }
                load()
            }
        }
    }
}
