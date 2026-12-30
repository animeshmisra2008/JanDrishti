package com.jandrishti.app.core.network

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException
import java.io.IOException

class ApiException(
    val code: String,
    override val message: String,
    val httpStatus: Int = 0,
    val requestId: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
    val retryAfterSeconds: Int? = null,
) : Exception(message) {
    val isNetwork: Boolean get() = httpStatus == 0 && code == CODE_NETWORK

    /** 4xx responses (except 401 and 429) are deterministic failures and must never be auto-retried. */
    val isPermanentClientError: Boolean
        get() = httpStatus in 400..499 && httpStatus != 401 && httpStatus != 429

    val isUnauthorized: Boolean get() = httpStatus == 401

    companion object {
        const val CODE_NETWORK = "NETWORK_ERROR"
        const val CODE_UNEXPECTED = "UNEXPECTED_ERROR"
    }
}

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class Failure(val error: ApiException) : ApiResult<Nothing>

    val isSuccess: Boolean get() = this is Success
}

inline fun <T> ApiResult<T>.onSuccess(block: (T) -> Unit): ApiResult<T> {
    if (this is ApiResult.Success) block(data)
    return this
}

inline fun <T> ApiResult<T>.onFailure(block: (ApiException) -> Unit): ApiResult<T> {
    if (this is ApiResult.Failure) block(error)
    return this
}

fun ApiResult<*>.errorOrNull(): ApiException? = (this as? ApiResult.Failure)?.error

fun ApiResult<*>.errorMessageOrNull(): String? = (this as? ApiResult.Failure)?.error?.message

/** Parses the backend error envelope; never throws on malformed bodies. */
object ApiErrorParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseEnvelope(body: String?): ErrorEnvelope? {
        val raw = body?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return runCatching { json.decodeFromString<ErrorEnvelope>(raw) }.getOrNull()
    }

    fun extractFieldErrors(envelope: ErrorEnvelope?): Map<String, String> {
        val details = envelope?.error?.details as? JsonArray ?: return emptyMap()
        val result = linkedMapOf<String, String>()
        for (element in details) {
            val obj = element as? JsonObject ?: continue
            val field = obj["field"]?.jsonPrimitive?.content ?: continue
            val reason = obj["reason"]?.jsonPrimitive?.content
                ?: obj["message"]?.jsonPrimitive?.content
                ?: "Invalid value"
            result[field] = reason
        }
        return result
    }

    fun fromHttpException(e: HttpException): ApiException {
        val status = e.code()
        val rawBody = runCatching { e.response()?.errorBody()?.string() }.getOrNull()
        val envelope = parseEnvelope(rawBody)
        val retryAfter = e.response()?.headers()?.get("Retry-After")?.trim()?.toIntOrNull()
        val fallbackMessage = when (status) {
            401 -> "Your session has expired. Please sign in again."
            403 -> "You don't have permission to do that."
            404 -> "We couldn't find what you were looking for."
            429 -> "Too many requests. Please wait a moment and try again."
            in 500..599 -> "JanDrishti is having trouble right now. Please try again."
            else -> "Request failed (HTTP $status)."
        }
        return ApiException(
            code = envelope?.error?.code ?: "HTTP_$status",
            message = envelope?.error?.message?.takeIf { it.isNotBlank() } ?: fallbackMessage,
            httpStatus = status,
            requestId = envelope?.error?.request_id ?: e.response()?.headers()?.get("X-Request-ID"),
            fieldErrors = extractFieldErrors(envelope),
            retryAfterSeconds = retryAfter,
        )
    }

    fun fromThrowable(e: Throwable): ApiException = when (e) {
        is ApiException -> e
        is HttpException -> fromHttpException(e)
        is IOException -> ApiException(
            code = ApiException.CODE_NETWORK,
            message = "Can't reach JanDrishti. Check your internet connection and try again.",
            httpStatus = 0,
        )
        else -> ApiException(
            code = ApiException.CODE_UNEXPECTED,
            message = e.message?.takeIf { it.isNotBlank() } ?: "Couldn't complete that request. Check your connection and try again.",
            httpStatus = 0,
        )
    }
}

suspend fun <T> apiCall(block: suspend () -> T): ApiResult<T> = try {
    ApiResult.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: HttpException) {
    ApiResult.Failure(ApiErrorParser.fromHttpException(e))
} catch (e: IOException) {
    ApiResult.Failure(ApiErrorParser.fromThrowable(e))
} catch (e: Exception) {
    ApiResult.Failure(ApiErrorParser.fromThrowable(e))
}
