package com.jandrishti.app.core.network

import com.jandrishti.app.core.datastore.SessionPreferences
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class PlainApi

sealed interface RefreshOutcome {
    data class Success(val accessToken: String) : RefreshOutcome
    data object SessionExpired : RefreshOutcome
    data object NetworkError : RefreshOutcome
}

/**
 * Rotating refresh-token exchange shared by the OkHttp Authenticator and the upload worker.
 * Serialised with a mutex so concurrent 401s never redeem the same refresh token twice.
 */
@Singleton
class TokenRefresher @Inject constructor(
    private val preferences: SessionPreferences,
    @PlainApi private val plainApi: JanDrishtiApi,
) {
    private val mutex = Mutex()

    /** Refreshes unless another caller already replaced [failedAccessToken]. */
    suspend fun refresh(failedAccessToken: String?): RefreshOutcome = mutex.withLock {
        val session = preferences.currentSession()
        val current = session.accessToken
        if (!current.isNullOrBlank() && current != failedAccessToken) {
            return@withLock RefreshOutcome.Success(current)
        }
        redeemLocked(session.refreshToken)
    }

    /** Unconditional refresh, used by the worker when an authenticated call still returns 401. */
    suspend fun refreshNow(): RefreshOutcome = mutex.withLock {
        redeemLocked(preferences.refreshToken())
    }

    private suspend fun redeemLocked(refreshToken: String?): RefreshOutcome {
        if (refreshToken.isNullOrBlank()) {
            preferences.clearAuth()
            return RefreshOutcome.SessionExpired
        }
        return try {
            val response = plainApi.refresh(RefreshBody(refreshToken))
            preferences.saveAuth(response)
            RefreshOutcome.Success(response.access_token)
        } catch (e: HttpException) {
            if (e.code() == 400 || e.code() == 401 || e.code() == 403) {
                preferences.clearAuth()
                RefreshOutcome.SessionExpired
            } else {
                RefreshOutcome.NetworkError
            }
        } catch (e: IOException) {
            RefreshOutcome.NetworkError
        } catch (e: Exception) {
            RefreshOutcome.NetworkError
        }
    }
}
