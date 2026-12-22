package com.jandrishti.app.feature.authentication

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jandrishti.app.core.common.PhoneUtils
import com.jandrishti.app.core.network.ApiException
import com.jandrishti.app.core.network.ApiResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SignInStep { PHONE, OTP }

data class SignInUiState(
    val step: SignInStep = SignInStep.PHONE,
    val phone: String = "",
    val phoneError: String? = null,
    val otp: String = "",
    val otpError: String? = null,
    val challengeId: String? = null,
    val devOtp: String? = null,
    val resendSeconds: Int = 0,
    val expiresInSeconds: Int = 300,
    val isLoading: Boolean = false,
    val error: String? = null,
    val signedIn: Boolean = false,
)

@HiltViewModel
class SignInViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SignInUiState())
    val state: StateFlow<SignInUiState> = _state.asStateFlow()

    private var countdownJob: Job? = null

    fun onPhoneChange(raw: String) {
        _state.update { it.copy(phone = PhoneUtils.sanitizeTyping(raw), phoneError = null, error = null) }
    }

    fun sendOtp() {
        val phone = _state.value.phone
        val validation = PhoneUtils.errorFor(phone)
        if (validation != null) {
            _state.update { it.copy(phoneError = validation, error = null) }
            return
        }
        if (_state.value.isLoading) return
        _state.update { it.copy(isLoading = true, error = null, phoneError = null) }
        viewModelScope.launch {
            when (val result = authRepository.requestOtp(phone)) {
                is ApiResult.Success -> {
                    val data = result.data
                    _state.update {
                        it.copy(
                            step = SignInStep.OTP,
                            isLoading = false,
                            challengeId = data.challenge_id,
                            devOtp = data.dev_otp,
                            resendSeconds = data.resend_after_seconds.coerceAtLeast(0),
                            expiresInSeconds = data.expires_in_seconds,
                            otp = "",
                            otpError = null,
                            error = null,
                        )
                    }
                    startCountdown(data.resend_after_seconds)
                }
                is ApiResult.Failure -> {
                    val err = result.error
                    _state.update {
                        it.copy(
                            isLoading = false,
                            phoneError = if (err.code == "INVALID_PHONE_NUMBER" || err.httpStatus == 422) err.message else it.phoneError,
                            error = if (err.code == "INVALID_PHONE_NUMBER" || err.httpStatus == 422) null else err.message,
                        )
                    }
                }
            }
        }
    }

    fun onOtpChange(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(OTP_LENGTH)
        _state.update { it.copy(otp = digits, otpError = null, error = null) }
    }

    fun autofillDevOtp() {
        val dev = _state.value.devOtp ?: return
        _state.update { it.copy(otp = dev.filter { ch -> ch.isDigit() }.take(OTP_LENGTH), otpError = null, error = null) }
    }

    fun verifyOtp() {
        val current = _state.value
        if (current.isLoading) return
        val challengeId = current.challengeId
        if (challengeId.isNullOrBlank()) {
            _state.update { it.copy(otpError = "Request a new OTP to continue.", error = null) }
            return
        }
        if (current.otp.length != OTP_LENGTH) {
            _state.update { it.copy(otpError = "Enter the 6-digit OTP sent to your mobile.", error = null) }
            return
        }
        _state.update { it.copy(isLoading = true, otpError = null, error = null) }
        viewModelScope.launch {
            when (val result = authRepository.verifyOtp(challengeId, current.otp)) {
                is ApiResult.Success -> {
                    countdownJob?.cancel()
                    _state.update { it.copy(isLoading = false, signedIn = true, resendSeconds = 0, error = null) }
                }
                is ApiResult.Failure -> {
                    val err: ApiException = result.error
                    _state.update {
                        it.copy(
                            isLoading = false,
                            otpError = when (err.code) {
                                "OTP_EXPIRED" -> "This OTP has expired. Request a new OTP."
                                "CHALLENGE_NOT_FOUND" -> "This sign-in attempt is no longer valid. Request a new OTP."
                                else -> err.message
                            },
                            error = if (err.code == "TOO_MANY_ATTEMPTS" || err.httpStatus == 429) err.message else null,
                        )
                    }
                }
            }
        }
    }

    /** Resend is allowed once the countdown reaches zero; never blocks editing the phone or going back. */
    fun resendOtp() {
        if (_state.value.resendSeconds > 0 || _state.value.isLoading) return
        sendOtp()
    }

    fun changePhone() {
        countdownJob?.cancel()
        _state.update {
            SignInUiState(
                step = SignInStep.PHONE,
                phone = it.phone,
                phoneError = null,
                error = null,
            )
        }
    }

    private fun startCountdown(seconds: Int) {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            var remaining = seconds.coerceAtLeast(0)
            _state.update { it.copy(resendSeconds = remaining) }
            while (remaining > 0 && isActive) {
                delay(1_000)
                remaining -= 1
                _state.update { s -> s.copy(resendSeconds = remaining) }
            }
        }
    }

    companion object {
        const val OTP_LENGTH = 6
    }
}
