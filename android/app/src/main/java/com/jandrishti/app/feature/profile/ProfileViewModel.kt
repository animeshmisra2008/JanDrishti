package com.jandrishti.app.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jandrishti.app.core.common.AppLocation
import com.jandrishti.app.core.database.OutboxWithPhotos
import com.jandrishti.app.core.datastore.SessionPreferences
import com.jandrishti.app.core.datastore.SessionState
import com.jandrishti.app.core.location.LocationRepository
import com.jandrishti.app.core.network.ApiResult
import com.jandrishti.app.core.network.JanDrishtiApi
import com.jandrishti.app.core.network.ReportSummary
import com.jandrishti.app.core.network.apiCall
import com.jandrishti.app.feature.authentication.AuthRepository
import com.jandrishti.app.feature.reports.data.OutboxRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val session: SessionState = SessionState(),
    val location: AppLocation = AppLocation.DEMO,
    val myReports: List<ReportSummary> = emptyList(),
    val outbox: List<OutboxWithPhotos> = emptyList(),
    val loadingReports: Boolean = false,
    val reportsError: String? = null,
    val message: String? = null,
    val showLanguages: Boolean = false,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val api: JanDrishtiApi,
    private val preferences: SessionPreferences,
    private val authRepository: AuthRepository,
    private val locationRepository: LocationRepository,
    outboxRepository: OutboxRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.session.collect { session ->
                val previous = _state.value.session
                _state.update { it.copy(session = session) }
                if (previous.user?.id != session.user?.id || _state.value.myReports.isEmpty()) {
                    loadReports()
                }
            }
        }
        viewModelScope.launch {
            locationRepository.location.collect { location ->
                _state.update { it.copy(location = location) }
            }
        }
        viewModelScope.launch {
            outboxRepository.observeAll().collect { items -> _state.update { it.copy(outbox = items) } }
        }
    }

    fun loadReports() {
        if (!_state.value.session.isSignedIn) {
            _state.update { it.copy(myReports = emptyList(), loadingReports = false, reportsError = null) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loadingReports = true, reportsError = null) }
            when (val result = apiCall { api.myReports() }) {
                is ApiResult.Success -> _state.update { it.copy(loadingReports = false, myReports = result.data.items) }
                is ApiResult.Failure -> _state.update { it.copy(loadingReports = false, reportsError = result.error.message) }
            }
        }
    }

    fun setLanguage(code: String) {
        viewModelScope.launch {
            _state.update { it.copy(showLanguages = false) }
            preferences.setLocalLanguage(code)
            if (_state.value.session.isSignedIn) {
                when (val result = authRepository.updateProfile(preferredLanguage = code)) {
                    is ApiResult.Success -> _state.update { it.copy(message = "Language preference saved.") }
                    is ApiResult.Failure -> _state.update { it.copy(message = "Saved on this device. ${result.error.message}") }
                }
            } else {
                _state.update { it.copy(message = "Language preference saved on this device.") }
            }
        }
    }

    fun toggleLanguages() = _state.update { it.copy(showLanguages = !it.showLanguages) }

    fun dismissLanguageBanner() {
        viewModelScope.launch { authRepository.setLanguageBannerDismissed(true) }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            _state.update { it.copy(myReports = emptyList()) }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }
}
