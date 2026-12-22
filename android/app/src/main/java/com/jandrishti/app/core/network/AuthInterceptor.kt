package com.jandrishti.app.core.network

import com.jandrishti.app.core.datastore.SessionPreferences
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import javax.inject.Inject
import javax.inject.Singleton

/** Marker tag for guest-readable endpoints that also accept an optional Bearer token. */
class OptionalAuth

@Singleton
class AuthInterceptor @Inject constructor(
    private val preferences: SessionPreferences,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val path = original.url.encodedPath
        val method = original.method

        val publicOnly = path.startsWith("/api/v1/auth/") ||
            path == "/api/v1/config" ||
            path.startsWith("/api/v1/locations") ||
            path.startsWith("/api/v1/toilets") ||
            (method == "GET" && path.startsWith("/api/v1/media/")) ||
            path == "/api/v1/health" ||
            path == "/health"
        if (publicOnly) return chain.proceed(original)

        val reportPath = path.removePrefix("/api/v1/reports/")
        val optionalAuth = method == "GET" && (path == "/api/v1/reports/nearby" ||
            path == "/api/v1/reports/duplicates" ||
            (path.startsWith("/api/v1/reports/") && reportPath.isNotEmpty() && !reportPath.contains('/') && reportPath != "mine"))

        val token = runBlocking { preferences.accessToken() }
        val builder = original.newBuilder()
        if (optionalAuth) builder.tag(OptionalAuth::class.java, OptionalAuth())
        if (!token.isNullOrBlank()) builder.header("Authorization", "Bearer $token")
        return chain.proceed(builder.build())
    }
}

/**
 * Refreshes an expired access token once on 401 and replays the request.
 * Optional-auth GETs fall back to a guest call when refresh fails, so public browsing never breaks.
 */
@Singleton
class TokenAuthenticator @Inject constructor(
    private val refresher: TokenRefresher,
) : Authenticator {
    override fun authenticate(route: Route?, response: Response): Request? {
        if (responseCount(response) >= 2) return null
        val failedToken = response.request.header("Authorization")?.removePrefix("Bearer ")?.trim()
        val optional = response.request.tag(OptionalAuth::class.java) != null
        return when (val outcome = runBlocking { refresher.refresh(failedToken) }) {
            is RefreshOutcome.Success -> response.request.newBuilder()
                .header("Authorization", "Bearer ${outcome.accessToken}")
                .build()
            RefreshOutcome.SessionExpired -> if (optional) {
                response.request.newBuilder().removeHeader("Authorization").build()
            } else {
                null
            }
            RefreshOutcome.NetworkError -> null
        }
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }
}
