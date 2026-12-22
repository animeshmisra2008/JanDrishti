package com.jandrishti.app.feature.tracking

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jandrishti.app.core.datastore.SessionPreferences
import com.jandrishti.app.core.datastore.SessionState
import com.jandrishti.app.core.network.ApiResult
import com.jandrishti.app.core.network.JanDrishtiApi
import com.jandrishti.app.core.network.ReportDetail
import com.jandrishti.app.core.network.VerificationRequest
import com.jandrishti.app.core.network.apiCall
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReportDetailUiState(
    val report: ReportDetail? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val session: SessionState = SessionState(),
    val supportBusy: Boolean = false,
    val message: String? = null,
    val tabResolved: Boolean = false,
    val verificationNote: String = "",
    val verifying: Boolean = false,
    val verificationError: String? = null,
)

@HiltViewModel
class ReportDetailViewModel @Inject constructor(
    private val api: JanDrishtiApi,
    private val preferences: SessionPreferences,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val reportId: String = savedStateHandle.get<String>("reportId").orEmpty()

    private val _state = MutableStateFlow(ReportDetailUiState())
    val state: StateFlow<ReportDetailUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.session.collect { session -> _state.update { it.copy(session = session) } }
        }
        load()
    }

    fun load() {
        if (reportId.isBlank()) {
            _state.update { it.copy(loading = false, error = "This report link is invalid.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = apiCall { api.reportDetail(reportId) }) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        loading = false,
                        report = result.data,
                        error = null,
                        tabResolved = result.data.can_verify || result.data.status in setOf("resolved", "verified", "reopened"),
                    )
                }
                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.message)
                }
            }
        }
    }

    fun setTabResolved(resolved: Boolean) = _state.update { it.copy(tabResolved = resolved) }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun toggleSupport() {
        val report = _state.value.report ?: return
        if (!_state.value.session.isSignedIn) {
            _state.update { it.copy(message = "Sign in to support a report.") }
            return
        }
        if (_state.value.supportBusy) return
        viewModelScope.launch {
            _state.update { it.copy(supportBusy = true) }
            val result = if (report.has_supported) {
                apiCall { api.unsupportReport(report.id) }
            } else {
                apiCall { api.supportReport(report.id) }
            }
            when (result) {
                is ApiResult.Success -> _state.update { current ->
                    current.copy(
                        supportBusy = false,
                        report = current.report?.copy(
                            support_count = result.data.support_count,
                            has_supported = result.data.supported,
                        ),
                    )
                }
                is ApiResult.Failure -> _state.update {
                    it.copy(supportBusy = false, message = result.error.message)
                }
            }
        }
    }

    fun onVerificationNoteChange(note: String) =
        _state.update { it.copy(verificationNote = note.take(500), verificationError = null) }

    fun verify(accept: Boolean) {
        val report = _state.value.report ?: return
        if (!report.can_verify || _state.value.verifying) return
        val note = _state.value.verificationNote.trim()
        if (!accept && note.length < 2) {
            _state.update { it.copy(verificationError = "Add a short reason so the team knows what is still wrong.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(verifying = true, verificationError = null) }
            val result = apiCall {
                api.verifyReport(
                    report.id,
                    VerificationRequest(
                        decision = if (accept) "accept" else "reopen",
                        note = note.takeIf { it.isNotEmpty() },
                    ),
                )
            }
            when (result) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        verifying = false,
                        report = result.data,
                        verificationNote = "",
                        message = if (accept) "Thanks! The report is marked fixed." else "Reopened. The team has been notified.",
                    )
                }
                is ApiResult.Failure -> _state.update {
                    it.copy(verifying = false, verificationError = result.error.message)
                }
            }
        }
    }
}
