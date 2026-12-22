package com.jandrishti.app.feature.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jandrishti.app.core.database.OutboxWithPhotos
import com.jandrishti.app.core.datastore.SessionPreferences
import com.jandrishti.app.core.datastore.SessionState
import com.jandrishti.app.core.network.ApiResult
import com.jandrishti.app.core.network.JanDrishtiApi
import com.jandrishti.app.core.network.ReportSummary
import com.jandrishti.app.core.network.apiCall
import com.jandrishti.app.feature.reports.data.OutboxRepository
import com.jandrishti.app.feature.reports.data.QueueOutcome
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ActivityUiState(
    val items: List<OutboxWithPhotos> = emptyList(),
    val myReports: List<ReportSummary> = emptyList(),
    val session: SessionState = SessionState(),
    val loadingReports: Boolean = false,
    val reportsError: String? = null,
    val message: String? = null,
)

@HiltViewModel
class ActivityViewModel @Inject constructor(
    private val repository: OutboxRepository,
    private val api: JanDrishtiApi,
    private val preferences: SessionPreferences,
) : ViewModel() {

    private val _state = MutableStateFlow(ActivityUiState())
    val state: StateFlow<ActivityUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeAll().collect { items -> _state.update { it.copy(items = items) } }
        }
        viewModelScope.launch {
            preferences.session.collect { session ->
                val signedInChanged = _state.value.session.isSignedIn != session.isSignedIn
                _state.update { it.copy(session = session) }
                if (signedInChanged || _state.value.myReports.isEmpty()) loadMyReports()
            }
        }
    }

    fun loadMyReports() {
        if (!_state.value.session.isSignedIn) {
            _state.update { it.copy(myReports = emptyList(), loadingReports = false, reportsError = null) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loadingReports = true, reportsError = null) }
            when (val result = apiCall { api.myReports() }) {
                is ApiResult.Success -> _state.update {
                    it.copy(loadingReports = false, myReports = result.data.items)
                }
                is ApiResult.Failure -> _state.update {
                    it.copy(loadingReports = false, reportsError = result.error.message)
                }
            }
        }
    }

    fun retry(id: String) {
        viewModelScope.launch {
            when (val outcome = repository.retryFailed(id)) {
                is QueueOutcome.Error -> _state.update { it.copy(message = outcome.message) }
                else -> _state.update { it.copy(message = null) }
            }
        }
    }

    fun discard(id: String) {
        viewModelScope.launch {
            repository.discard(id)
            _state.update { it.copy(message = "Draft discarded from this device.") }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }
}
