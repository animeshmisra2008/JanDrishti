package com.jandrishti.app.feature.reports

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jandrishti.app.core.common.AppLocation
import com.jandrishti.app.core.common.DraftField
import com.jandrishti.app.core.common.OutboxState
import com.jandrishti.app.core.datastore.SessionPreferences
import com.jandrishti.app.core.datastore.SessionState
import com.jandrishti.app.core.database.OutboxWithPhotos
import com.jandrishti.app.core.location.LocationRepository
import com.jandrishti.app.core.network.ApiResult
import com.jandrishti.app.core.network.DuplicateCandidate
import com.jandrishti.app.core.network.JanDrishtiApi
import com.jandrishti.app.core.network.LocationResult
import com.jandrishti.app.core.network.apiCall
import com.jandrishti.app.feature.reports.data.ImageProcessor
import com.jandrishti.app.feature.reports.data.OutboxRepository
import com.jandrishti.app.feature.reports.data.QueueOutcome
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PhotoUi(val id: Long, val path: String)

data class SubmittedInfo(val trackingCode: String, val reportId: String)

data class ReportIssueUiState(
    val draftId: String? = null,
    val category: String? = null,
    val title: String = "",
    val description: String = "",
    val landmark: String = "",
    val addressText: String = "",
    val ward: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val photos: List<PhotoUi> = emptyList(),
    val location: AppLocation = AppLocation.DEMO,
    val session: SessionState = SessionState(),
    val fieldErrors: Map<DraftField, String> = emptyMap(),
    val duplicates: List<DuplicateCandidate> = emptyList(),
    val duplicatesDismissed: Boolean = false,
    val busy: Boolean = false,
    val importingPhoto: Boolean = false,
    val message: String? = null,
    val queuedState: OutboxState? = null,
    val queuedError: String? = null,
    val submitted: SubmittedInfo? = null,
    val showSignInPrompt: Boolean = false,
    val locationQuery: String = "",
    val locationResults: List<LocationResult> = emptyList(),
)

@HiltViewModel
class ReportIssueViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: OutboxRepository,
    private val api: JanDrishtiApi,
    private val locationRepository: LocationRepository,
    private val preferences: SessionPreferences,
) : ViewModel() {

    private val _state = MutableStateFlow(ReportIssueUiState())
    val state: StateFlow<ReportIssueUiState> = _state.asStateFlow()

    private var saveJob: Job? = null
    private var duplicatesJob: Job? = null
    private var searchJob: Job? = null
    private var hydrated = false

    init {
        viewModelScope.launch {
            locationRepository.location.collect { location ->
                _state.update { current ->
                    if (current.addressText.isBlank()) {
                        current.copy(
                            location = location,
                            latitude = current.latitude ?: location.latitude,
                            longitude = current.longitude ?: location.longitude,
                            ward = current.ward ?: location.ward,
                            addressText = location.label,
                        )
                    } else {
                        current.copy(location = location)
                    }
                }
                scheduleDuplicates()
            }
        }
        viewModelScope.launch {
            preferences.session.collect { session -> _state.update { it.copy(session = session) } }
        }
        viewModelScope.launch {
            val draft = repository.ensureDraft()
            _state.update { it.copy(draftId = draft.id) }
            hydrate(draft.id)
            observeDraft(draft.id)
        }
    }

    private suspend fun hydrate(id: String) {
        val item = repository.getItem(id) ?: return
        if (hydrated) return
        hydrated = true
        _state.update {
            it.copy(
                category = item.item.category,
                title = item.item.title,
                description = item.item.description,
                landmark = item.item.landmark,
                addressText = item.item.addressText,
                ward = item.item.ward,
                latitude = item.item.latitude,
                longitude = item.item.longitude,
                photos = item.photos.map { photo -> PhotoUi(photo.id, photo.localPath) },
                queuedState = item.item.outboxState,
                queuedError = item.item.errorMessage,
            )
        }
    }

    private fun observeDraft(id: String) {
        viewModelScope.launch {
            repository.observeItem(id).collect { item ->
                if (item == null) return@collect
                applyOutbox(item)
            }
        }
    }

    private fun applyOutbox(item: OutboxWithPhotos) {
        _state.update { current ->
            val submitted = if (item.item.outboxState == OutboxState.SUBMITTED) {
                val code = item.item.trackingCode
                val reportId = item.item.serverReportId
                if (code != null && reportId != null) SubmittedInfo(code, reportId) else current.submitted
            } else {
                current.submitted
            }
            current.copy(
                photos = item.photos.map { photo -> PhotoUi(photo.id, photo.localPath) },
                queuedState = item.item.outboxState,
                queuedError = item.item.errorMessage,
                submitted = submitted,
            )
        }
    }

    fun onCategoryChange(category: String) {
        _state.update { it.copy(category = category, fieldErrors = it.fieldErrors - DraftField.CATEGORY) }
        scheduleSave()
        scheduleDuplicates()
    }

    fun onTitleChange(title: String) {
        _state.update { it.copy(title = title, fieldErrors = it.fieldErrors - DraftField.TITLE) }
        scheduleSave()
        scheduleDuplicates()
    }

    fun onDescriptionChange(description: String) {
        _state.update { it.copy(description = description, fieldErrors = it.fieldErrors - DraftField.DESCRIPTION) }
        scheduleSave()
        scheduleDuplicates()
    }

    fun onLandmarkChange(landmark: String) {
        _state.update { it.copy(landmark = landmark) }
        scheduleSave()
    }

    fun onAddressChange(address: String) {
        _state.update { it.copy(addressText = address, fieldErrors = it.fieldErrors - DraftField.ADDRESS) }
        scheduleSave()
    }

    fun onLocationSelected(result: LocationResult) {
        _state.update {
            it.copy(
                latitude = result.latitude,
                longitude = result.longitude,
                ward = result.ward,
                addressText = result.label,
                locationQuery = "",
                locationResults = emptyList(),
                fieldErrors = it.fieldErrors - DraftField.LOCATION,
            )
        }
        scheduleSave()
        scheduleDuplicates()
    }

    fun useCurrentLocation() {
        viewModelScope.launch {
            _state.update { it.copy(message = "Fetching your location…") }
            val location = locationRepository.current()
            _state.update {
                it.copy(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    ward = location.ward,
                    addressText = it.addressText.ifBlank { location.label },
                    message = null,
                )
            }
            scheduleSave()
            scheduleDuplicates()
        }
    }

    fun onLocationQueryChange(query: String) {
        _state.update { it.copy(locationQuery = query) }
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _state.update { it.copy(locationResults = emptyList()) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(300)
            when (val result = apiCall { api.searchLocations(query.trim()) }) {
                is ApiResult.Success -> _state.update { it.copy(locationResults = result.data.results) }
                is ApiResult.Failure -> _state.update { it.copy(locationResults = emptyList()) }
            }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun addPhotoFromUri(uri: Uri) {
        val draftId = _state.value.draftId ?: return
        if (_state.value.importingPhoto) return
        viewModelScope.launch {
            _state.update { it.copy(importingPhoto = true, message = null) }
            val result = runCatching { ImageProcessor.importFromUri(context, uri) }
            result.fold(
                onSuccess = { path ->
                    repository.addPhoto(draftId, path)
                    _state.update { it.copy(importingPhoto = false, fieldErrors = it.fieldErrors - DraftField.PHOTOS) }
                },
                onFailure = { error ->
                    _state.update { it.copy(importingPhoto = false, message = error.message ?: "Couldn't add that photo.") }
                },
            )
        }
    }

    fun addPhotoFromFile(path: String) {
        val draftId = _state.value.draftId ?: return
        viewModelScope.launch {
            _state.update { it.copy(importingPhoto = true, message = null) }
            val result = runCatching { ImageProcessor.importFromFile(context, path) }
            result.fold(
                onSuccess = { processed ->
                    repository.addPhoto(draftId, processed)
                    _state.update { it.copy(importingPhoto = false, fieldErrors = it.fieldErrors - DraftField.PHOTOS) }
                },
                onFailure = { error ->
                    _state.update { it.copy(importingPhoto = false, message = error.message ?: "Couldn't add that photo.") }
                },
            )
        }
    }

    fun removePhoto(photoId: Long) {
        viewModelScope.launch { repository.removePhoto(photoId) }
    }

    fun dismissDuplicates() = _state.update { it.copy(duplicatesDismissed = true) }

    fun dismissSignInPrompt() = _state.update { it.copy(showSignInPrompt = false) }

    fun submit() {
        val draftId = _state.value.draftId ?: return
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, message = null) }
            when (val outcome = repository.queueSubmission(draftId)) {
                is QueueOutcome.Queued -> _state.update { it.copy(busy = false, queuedState = OutboxState.QUEUED) }
                is QueueOutcome.Invalid -> _state.update {
                    it.copy(busy = false, fieldErrors = outcome.errors)
                }
                QueueOutcome.NotSignedIn -> _state.update { it.copy(busy = false, showSignInPrompt = true) }
                is QueueOutcome.Error -> _state.update { it.copy(busy = false, message = outcome.message) }
            }
        }
    }

    fun retryFailed() {
        val draftId = _state.value.draftId ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            when (val outcome = repository.retryFailed(draftId)) {
                is QueueOutcome.Queued -> _state.update { it.copy(busy = false) }
                is QueueOutcome.Error -> _state.update { it.copy(busy = false, message = outcome.message) }
                else -> _state.update { it.copy(busy = false) }
            }
        }
    }

    fun discardAndStartNew() {
        val draftId = _state.value.draftId ?: return
        viewModelScope.launch {
            repository.discard(draftId)
            hydrated = false
            _state.value = ReportIssueUiState()
            val draft = repository.ensureDraft()
            _state.update { it.copy(draftId = draft.id) }
            hydrate(draft.id)
            observeDraft(draft.id)
        }
    }

    private fun scheduleSave() {
        val draftId = _state.value.draftId ?: return
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(250)
            val current = _state.value
            repository.saveDraft(
                id = draftId,
                category = current.category,
                title = current.title,
                description = current.description,
                landmark = current.landmark,
                addressText = current.addressText,
                ward = current.ward,
                latitude = current.latitude,
                longitude = current.longitude,
            )
        }
    }

    private fun scheduleDuplicates() {
        val current = _state.value
        if (current.duplicatesDismissed) return
        val lat = current.latitude ?: return
        val lng = current.longitude ?: return
        duplicatesJob?.cancel()
        duplicatesJob = viewModelScope.launch {
            delay(600)
            val latest = _state.value
            when (
                val result = apiCall {
                    api.duplicateCandidates(
                        lat = lat,
                        lng = lng,
                        category = latest.category,
                        title = latest.title.takeIf { it.length >= 5 },
                        description = latest.description.takeIf { it.length >= 10 },
                    )
                }
            ) {
                is ApiResult.Success -> _state.update { it.copy(duplicates = result.data.candidates) }
                is ApiResult.Failure -> _state.update { it.copy(duplicates = emptyList()) }
            }
        }
    }

    /** Re-reads the persisted draft after sign-in so the form resumes exactly where it was. */
    fun refreshSession() {
        viewModelScope.launch {
            val session = preferences.currentSession()
            _state.update { it.copy(session = session) }
        }
    }

    suspend fun currentDraft(): OutboxWithPhotos? {
        val draftId = _state.value.draftId ?: return null
        return repository.observeItem(draftId).first()
    }
}
