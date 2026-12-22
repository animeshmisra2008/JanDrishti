package com.jandrishti.app.core.common

/**
 * Resolves API-relative URLs (media, seed images) against the API origin.
 * BuildConfig.API_BASE_URL is an origin such as "http://10.0.2.2:8000"; Retrofit uses origin + "/api/v1/".
 */
object UrlResolver {
    fun origin(baseUrl: String): String {
        val trimmed = baseUrl.trim().trimEnd('/')
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
        val withoutApi = withScheme
            .removeSuffix("/api/v1")
            .trimEnd('/')
        return withoutApi
    }

    fun apiBaseUrl(baseUrl: String): String = origin(baseUrl) + "/api/v1/"

    fun resolve(baseUrl: String, path: String?): String? {
        val raw = path?.trim()
        if (raw.isNullOrEmpty()) return null
        return when {
            raw.startsWith("http://") || raw.startsWith("https://") -> raw
            raw.startsWith("//") -> origin(baseUrl).substringBefore("://") + ":" + raw
            raw.startsWith("/") -> origin(baseUrl) + raw
            else -> origin(baseUrl) + "/" + raw
        }
    }
}
