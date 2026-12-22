package com.jandrishti.app.feature.toilets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jandrishti.app.core.common.AppLocation
import com.jandrishti.app.core.common.Catalogs
import com.jandrishti.app.core.location.LocationRepository
import com.jandrishti.app.core.network.ApiResult
import com.jandrishti.app.core.network.JanDrishtiApi
import com.jandrishti.app.core.network.ToiletOut
import com.jandrishti.app.core.network.apiCall
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ToiletFilter { ALL, FREE, ACCESSIBLE, WOMEN }

data class ToiletsUiState(
    val location: AppLocation = AppLocation.DEMO,
    val items: List<ToiletOut> = emptyList(),
    val total: Int = 0,
    val radiusM: Int = Catalogs.DEFAULT_RADIUS_M,
    val filter: ToiletFilter = ToiletFilter.ALL,
    val loading: Boolean = true,
    val error: String? = null,
)

@HiltViewModel
class ToiletsViewModel @Inject constructor(
    private val api: JanDrishtiApi,
    private val locationRepository: LocationRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ToiletsUiState())
    val state: StateFlow<ToiletsUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            locationRepository.location.collect { location ->
                _state.update { it.copy(location = location) }
                load()
            }
        }
    }

    fun setFilter(filter: ToiletFilter) {
        if (_state.value.filter == filter) return
        _state.update { it.copy(filter = filter) }
        load()
    }

    fun expandRadius() {
        _state.update { it.copy(radiusM = 5000) }
        load()
    }

    fun retry() = load()

    private fun load() {
        loadJob?.cancel()
        val current = _state.value
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val result = apiCall {
                api.toilets(
                    lat = current.location.latitude,
                    lng = current.location.longitude,
                    radiusM = current.radiusM,
                    free = if (current.filter == ToiletFilter.FREE) true else null,
                    accessible = if (current.filter == ToiletFilter.ACCESSIBLE) true else null,
                    women = if (current.filter == ToiletFilter.WOMEN) true else null,
                )
            }
            when (result) {
                is ApiResult.Success -> _state.update {
                    it.copy(loading = false, items = result.data.items, total = result.data.total, error = null)
                }
                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.message)
                }
            }
        }
    }
}
