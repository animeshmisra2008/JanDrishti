package com.jandrishti.app.feature.reports.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jandrishti.app.core.common.Idempotency
import com.jandrishti.app.core.common.OutboxState
import com.jandrishti.app.core.database.OutboxDao
import com.jandrishti.app.core.database.OutboxEntity
import com.jandrishti.app.core.database.OutboxPhotoEntity
import com.jandrishti.app.core.datastore.SessionPreferences
import com.jandrishti.app.core.network.ApiErrorParser
import com.jandrishti.app.core.network.CreateReportRequest
import com.jandrishti.app.core.network.JanDrishtiApi
import com.jandrishti.app.core.network.MediaOut
import com.jandrishti.app.core.network.RefreshOutcome
import com.jandrishti.app.core.network.ReportDetail
import com.jandrishti.app.core.network.TokenRefresher
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import java.io.File
import java.io.IOException

/**
 * Uploads one outbox item: media one-by-one (IDs persisted immediately), then POST /reports with the
 * stored Idempotency-Key. 5xx / 429 / network errors return Result.retry() (WorkManager exponential backoff);
 * deterministic 4xx errors mark the item FAILED and are only retried manually. Success is only recorded
 * after the server returns 201 with a real tracking code.
 */
@HiltWorker
class OutboxUploadWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val dao: OutboxDao,
    private val api: JanDrishtiApi,
    private val preferences: SessionPreferences,
    private val refresher: TokenRefresher,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val outboxId = inputData.getString(KEY_OUTBOX_ID) ?: return Result.failure()
        val loaded = dao.getItem(outboxId) ?: return Result.success() // draft discarded while work was queued
        val entity = loaded.item
        if (entity.outboxState == OutboxState.SUBMITTED) return Result.success()
        if (entity.outboxState == OutboxState.DRAFT) return Result.failure()

        val session = preferences.currentSession()
        if (!session.isSignedIn) {
            markFailed(outboxId, SESSION_EXPIRED_MESSAGE)
            return Result.failure()
        }

        val idempotencyKey = entity.idempotencyKey?.takeIf { Idempotency.isValid(it) } ?: Idempotency.newKey().also { key ->
            val current = dao.getEntity(outboxId) ?: return Result.success()
            dao.update(current.copy(idempotencyKey = key, updatedAt = System.currentTimeMillis()))
        }

        if (!markUploading(entity)) return Result.success()

        try {
            val photos = loaded.orderedPhotos
            if (photos.isEmpty()) {
                markFailed(outboxId, "No photos are attached to this report. Discard it and create a new report.")
                return Result.failure()
            }

            val mediaIds = mutableListOf<String>()
            for (photo in photos) {
                val alreadyUploaded = photo.remoteMediaId
                if (!alreadyUploaded.isNullOrBlank()) {
                    mediaIds += alreadyUploaded
                    continue
                }
                val media = uploadIssuePhoto(photo)
                dao.setPhotoRemoteId(photo.id, media.id)
                mediaIds += media.id
            }

            val current = dao.getEntity(outboxId) ?: return Result.success()
            if (current.outboxState == OutboxState.SUBMITTED) return Result.success()

            val request = CreateReportRequest(
                category = current.category.orEmpty(),
                title = current.title.trim(),
                description = current.description.trim(),
                landmark = current.landmark.trim().takeIf { it.isNotEmpty() },
                address_text = current.addressText.trim(),
                ward = current.ward?.trim()?.takeIf { it.isNotEmpty() },
                latitude = current.latitude ?: 0.0,
                longitude = current.longitude ?: 0.0,
                media_ids = mediaIds,
            )
            val detail = withAuthRetry { api.createReport(idempotencyKey, request) }
            markSubmitted(outboxId, detail)
            return Result.success()
        } catch (e: CancellationException) {
            markQueued(outboxId)
            throw e
        } catch (e: SessionExpiredException) {
            markFailed(outboxId, SESSION_EXPIRED_MESSAGE)
            return Result.failure()
        } catch (e: PermanentFailure) {
            markFailed(outboxId, e.message ?: "The server rejected this report.")
            return Result.failure()
        } catch (e: IOException) {
            // Offline, timeout, 5xx or 429: keep the item queued and let WorkManager retry with backoff.
            markQueued(outboxId)
            return Result.retry()
        } catch (e: Exception) {
            markFailed(outboxId, e.message?.takeIf { it.isNotBlank() } ?: "Upload failed. Please retry.")
            return Result.failure()
        }
    }

    private suspend fun uploadIssuePhoto(photo: OutboxPhotoEntity): MediaOut {
        val file = File(photo.localPath)
        if (!file.exists() || file.length() == 0L) {
            throw PermanentFailure("A photo for this report is missing on this device. Discard it and create a new report.")
        }
        val mime = when (file.extension.lowercase()) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> "image/jpeg"
        }
        val part = MultipartBody.Part.createFormData("file", file.name, file.asRequestBody(mime.toMediaType()))
        val kind = "issue".toRequestBody("text/plain".toMediaType())
        return withAuthRetry { api.uploadMedia(part, kind) }
    }

    /**
     * OkHttp's Authenticator already refreshes once on 401. If a 401 still reaches the worker,
     * try one explicit refresh + replay; if the session is gone, fail with a clear message.
     */
    private suspend fun <T> withAuthRetry(block: suspend () -> T): T {
        return try {
            block()
        } catch (e: HttpException) {
            if (e.code() == 401) {
                when (refresher.refreshNow()) {
                    is RefreshOutcome.Success -> try {
                        block()
                    } catch (second: HttpException) {
                        throw toFailure(second)
                    }
                    RefreshOutcome.SessionExpired -> throw SessionExpiredException()
                    RefreshOutcome.NetworkError -> throw IOException("Could not refresh the session right now.")
                }
            } else {
                throw toFailure(e)
            }
        }
    }

    private fun toFailure(e: HttpException): Exception {
        val status = e.code()
        val parsed = ApiErrorParser.fromHttpException(e)
        return when {
            status == 401 -> SessionExpiredException()
            status == 429 || status in 500..599 -> IOException(parsed.message)
            else -> PermanentFailure(parsed.message)
        }
    }

    private suspend fun markUploading(entity: OutboxEntity): Boolean {
        val current = dao.getEntity(entity.id) ?: return false
        if (current.outboxState == OutboxState.SUBMITTED) return false
        if (!current.outboxState.canTransitionTo(OutboxState.UPLOADING)) {
            // A previous worker may have failed transiently; QUEUED -> UPLOADING is the only valid path.
            return false
        }
        dao.update(
            current.copy(
                state = OutboxState.UPLOADING.name,
                errorMessage = null,
                attemptCount = current.attemptCount + 1,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        return true
    }

    private suspend fun markQueued(outboxId: String) {
        val current = dao.getEntity(outboxId) ?: return
        if (current.outboxState != OutboxState.UPLOADING && current.outboxState != OutboxState.QUEUED) return
        dao.update(
            current.copy(
                state = OutboxState.QUEUED.name,
                errorMessage = null,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    private suspend fun markFailed(outboxId: String, message: String) {
        runCatching {
            val current = dao.getEntity(outboxId) ?: return
            if (current.outboxState == OutboxState.SUBMITTED) return
            if (!current.outboxState.canTransitionTo(OutboxState.FAILED)) return
            dao.update(
                current.copy(
                    state = OutboxState.FAILED.name,
                    errorMessage = message,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    private suspend fun markSubmitted(outboxId: String, detail: ReportDetail) {
        val current = dao.getEntity(outboxId) ?: return
        if (!current.outboxState.canTransitionTo(OutboxState.SUBMITTED)) return
        dao.update(
            current.copy(
                state = OutboxState.SUBMITTED.name,
                serverReportId = detail.id,
                trackingCode = detail.tracking_code,
                serverStatus = detail.status,
                serverStatusLabel = detail.status_label,
                errorMessage = null,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        // Local copies are no longer needed once the server holds the media and the report exists.
        val photos = dao.getItem(outboxId)?.photos.orEmpty()
        photos.forEach { photo -> runCatching { File(photo.localPath).delete() } }
        dao.deletePhotosFor(outboxId)
    }

    private class PermanentFailure(message: String) : Exception(message)
    private class SessionExpiredException : Exception()

    companion object {
        const val KEY_OUTBOX_ID = "outbox_id"
        const val SESSION_EXPIRED_MESSAGE = "Session expired. Sign in and retry."
    }
}
