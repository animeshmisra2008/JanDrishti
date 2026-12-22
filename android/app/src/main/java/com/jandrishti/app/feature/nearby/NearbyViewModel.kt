package com.jandrishti.app.feature.nearby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jandrishti.app.core.common.AppLocation
import com.jandrishti.app.core.common.Catalogs
import com.jandrishti.app.core.datastore.SessionPreferences
import com.jandrishti.app.core.datastore.SessionState
import com.jandrishti.app.core.location.CurrentLocationResult
import com.jandrishti.app.core.location.LocationRepository
import com.jandrishti.app.core.network.ApiResult
import com.jandrishti.app.core.network.JanDrishtiApi
import com.jandrishti.app.core.network.LocationResult
import com.jandrishti.app.core.network.ReportSummary
import com.jandrishti.app.core.network.apiCall
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NearbyUiState(
    val location: AppLocation = AppLocation.DEMO,
    val session: SessionState = SessionState(),
    val reports: List<ReportSummary> = emptyList(),
    val total: Int = 0,
    val radiusM: Int = Catalogs.DEFAULT_RADIUS_M,
    val category: String? = null,
    val mapView: Boolean = false,
    val loading: Boolean = true,
    val error: String? = null,
    val supportBusyId: String? = null,
    val message: String? = null,
    val locationQuery: String = "",
    val locationResults: List<LocationResult> = emptyList(),
    val searchingLocations: Boolean = false,
)

@HiltViewModel
class NearbyViewModel @Inject constructor(
    private val api: JanDrishtiApi,
    private val locationRepository: LocationRepository,
    private val preferences: SessionPreferences,
) : ViewModel() {

    private val _state = MutableStateFlow(NearbyUiState())
    val state: StateFlow<NearbyUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            locationRepository.location.collect { location ->
                _state.update { it.copy(location = location) }
                load()
            }
        }
        viewModelScope.launch {
            preferences.session.collect { session -> _state.update { it.copy(session = session) } }
        }
    }

    fun refresh() = load()

    fun setRadius(radiusM: Int) {
        if (_state.value.radiusM == radiusM) return
        _state.update { it.copy(radiusM = radiusM) }
        load()
    }

    fun setCategory(category: String?) {
        if (_state.value.category == category) return
        _state.update { it.copy(category = category) }
        load()
    }

    fun toggleMap() = _state.update { it.copy(mapView = !it.mapView) }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    private fun load() {
        loadJob?.cancel()
        val current = _state.value
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val result = apiCall {
                api.nearbyReports(
                    lat = current.location.latitude,
                    lng = current.location.longitude,
                    radiusM = current.radiusM,
                    category = current.category,
                )
            }
            when (result) {
                is ApiResult.Success -> _state.update {
                    it.copy(loading = false, reports = result.data.items, total = result.data.total, error = null)
                }
                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.message)
                }
            }
        }
    }

    fun toggleSupport(report: ReportSummary) {
        if (!_state.value.session.isSignedIn) {
            _state.update { it.copy(message = "Sign in to support a report.") }
            return
        }
        if (_state.value.supportBusyId != null) return
        viewModelScope.launch {
            _state.update { it.copy(supportBusyId = report.id) }
            val result = if (report.has_supported) {
                apiCall { api.unsupportReport(report.id) }
            } else {
                apiCall { api.supportReport(report.id) }
            }
            when (result) {
                is ApiResult.Success -> _state.update { state ->
                    state.copy(
                        supportBusyId = null,
                        reports = state.reports.map { item ->
                            if (item.id == report.id) {
                                item.copy(
                                    support_count = result.data.support_count,
                                    has_supported = result.data.supported,
                                )
                            } else {
                                item
                            }
                        },
                    )
                }
                is ApiResult.Failure -> _state.update {
                    it.copy(supportBusyId = null, message = result.error.message)
                }
            }
        }
    }

    fun selectLocality(result: LocationResult) {
        viewModelScope.launch {
            locationRepository.selectLocality(result)
            _state.update { it.copy(locationQuery = "", locationResults = emptyList()) }
        }
    }

    fun useCurrentLocation() {
        viewModelScope.launch {
            when (val result = locationRepository.useCurrentLocation()) {
                is CurrentLocationResult.Updated ->
                    _state.update { it.copy(message = "Location updated to ${result.location.label}.") }
                CurrentLocationResult.PermissionDenied ->
                    _state.update { it.copy(message = "Location permission denied. Pick a locality or use the demo location.") }
                CurrentLocationResult.Unavailable ->
                    _state.update { it.copy(message = "Couldn't get a location fix. Pick a locality instead.") }
            }
        }
    }

    fun useDemoLocation() {
        viewModelScope.launch {
            locationRepository.useDemoLocation()
            _state.update { it.copy(message = "Using the Indiranagar demo location.") }
        }
    }

    fun onLocationQueryChange(query: String) {
        _state.update { it.copy(locationQuery = query) }
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _state.update { it.copy(locationResults = emptyList(), searchingLocations = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(300)
            _state.update { it.copy(searchingLocations = true) }
            when (val result = apiCall { api.searchLocations(trimmed) }) {
                is ApiResult.Success -> _state.update {
                    it.copy(locationResults = result.data.results, searchingLocations = false)
                }
                is ApiResult.Failure -> _state.update {
                    it.copy(locationResults = emptyList(), searchingLocations = false)
                }
            }
        }
    }
}
