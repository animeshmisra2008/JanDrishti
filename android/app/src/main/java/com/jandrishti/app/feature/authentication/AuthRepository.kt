package com.jandrishti.app.feature.authentication

import com.jandrishti.app.core.common.PhoneUtils
import com.jandrishti.app.core.datastore.SessionPreferences
import com.jandrishti.app.core.datastore.SessionState
import com.jandrishti.app.core.network.ApiResult
import com.jandrishti.app.core.network.AuthResponse
import com.jandrishti.app.core.network.JanDrishtiApi
import com.jandrishti.app.core.network.LogoutBody
import com.jandrishti.app.core.network.OtpRequestBody
import com.jandrishti.app.core.network.OtpRequestResponse
import com.jandrishti.app.core.network.OtpVerifyBody
import com.jandrishti.app.core.network.PatchUserRequest
import com.jandrishti.app.core.network.UserOut
import com.jandrishti.app.core.network.apiCall
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val api: JanDrishtiApi,
    private val preferences: SessionPreferences,
) {
    val session: Flow<SessionState> = preferences.session

    suspend fun requestOtp(nationalPhone: String): ApiResult<OtpRequestResponse> =
        apiCall { api.requestOtp(OtpRequestBody(PhoneUtils.toE164(nationalPhone))) }

    /** Verifies the OTP, persists the token pair, then refreshes the profile from GET /users/me. */
    suspend fun verifyOtp(challengeId: String, otp: String): ApiResult<AuthResponse> {
        val result = apiCall { api.verifyOtp(OtpVerifyBody(challengeId, otp)) }
        if (result is ApiResult.Success) {
            preferences.saveAuth(result.data)
            val me = apiCall { api.getMe() }
            if (me is ApiResult.Success) preferences.updateUser(me.data)
        }
        return result
    }

    suspend fun refreshProfile(): ApiResult<UserOut> {
        val result = apiCall { api.getMe() }
        if (result is ApiResult.Success) preferences.updateUser(result.data)
        return result
    }

    suspend fun updateProfile(
        displayName: String? = null,
        email: String? = null,
        preferredLanguage: String? = null,
        homeWard: String? = null,
    ): ApiResult<UserOut> {
        val result = apiCall {
            api.patchMe(
                PatchUserRequest(
                    display_name = displayName,
                    email = email,
                    preferred_language = preferredLanguage,
                    home_ward = homeWard,
                ),
            )
        }
        if (result is ApiResult.Success) preferences.updateUser(result.data)
        return result
    }

    /** Revokes the refresh token family server-side, then clears local tokens. Drafts stay untouched. */
    suspend fun logout() {
        val refresh = preferences.refreshToken()
        if (!refresh.isNullOrBlank()) {
            runCatching { api.logout(LogoutBody(refresh)) }
        }
        preferences.clearAuth()
    }

    suspend fun isSignedIn(): Boolean = preferences.currentSession().isSignedIn

    suspend fun setLocalLanguage(code: String) {
        preferences.setLocalLanguage(code)
    }

    suspend fun setLanguageBannerDismissed(dismissed: Boolean) {
        preferences.setLanguageBannerDismissed(dismissed)
    }
}
