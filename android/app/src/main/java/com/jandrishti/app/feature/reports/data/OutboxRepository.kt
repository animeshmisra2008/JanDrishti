package com.jandrishti.app.feature.reports.data

import com.jandrishti.app.core.common.DraftField
import com.jandrishti.app.core.common.DraftInput
import com.jandrishti.app.core.common.DraftValidator
import com.jandrishti.app.core.common.Idempotency
import com.jandrishti.app.core.common.OutboxState
import com.jandrishti.app.core.database.OutboxDao
import com.jandrishti.app.core.database.OutboxEntity
import com.jandrishti.app.core.database.OutboxPhotoEntity
import com.jandrishti.app.core.database.OutboxWithPhotos
import com.jandrishti.app.core.datastore.SessionPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

sealed interface QueueOutcome {
    data class Queued(val outboxId: String) : QueueOutcome
    data class Invalid(val errors: Map<DraftField, String>) : QueueOutcome
    data object NotSignedIn : QueueOutcome
    data class Error(val message: String) : QueueOutcome
}

/** Single source of truth for report drafts and the durable upload outbox (Room + WorkManager). */
@Singleton
class OutboxRepository @Inject constructor(
    private val dao: OutboxDao,
    private val scheduler: OutboxScheduler,
    private val preferences: SessionPreferences,
) {
    private val draftMutex = Mutex()

    fun observeDraft(): Flow<OutboxWithPhotos?> = dao.observeDraft()

    fun observeAll(): Flow<List<OutboxWithPhotos>> = dao.observeAll()

    fun observeUnsubmitted(): Flow<List<OutboxWithPhotos>> = dao.observeUnsubmitted()

    fun observeItem(id: String): Flow<OutboxWithPhotos?> = dao.observeItem(id)

    suspend fun getItem(id: String): OutboxWithPhotos? = dao.getItem(id)

    /** Returns the single editable draft, creating it on first use. */
    suspend fun ensureDraft(): OutboxEntity = draftMutex.withLock {
        dao.getDraft()?.let { return@withLock it }
        val now = System.currentTimeMillis()
        val draft = OutboxEntity(
            id = UUID.randomUUID().toString(),
            state = OutboxState.DRAFT.name,
            createdAt = now,
            updatedAt = now,
        )
        dao.insert(draft)
        draft
    }

    suspend fun saveDraft(
        id: String,
        category: String?,
        title: String,
        description: String,
        landmark: String,
        addressText: String,
        ward: String?,
        latitude: Double?,
        longitude: Double?,
    ) {
        val existing = dao.getEntity(id) ?: return
        if (existing.outboxState != OutboxState.DRAFT) return
        dao.update(
            existing.copy(
                category = category,
                title = title,
                description = description,
                landmark = landmark,
                addressText = addressText,
                ward = ward,
                latitude = latitude,
                longitude = longitude,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    /** Persists an imported photo (already copied into app-private storage) on the draft. */
    suspend fun addPhoto(outboxId: String, localPath: String): Boolean {
        val existing = dao.getEntity(outboxId) ?: return false
        if (existing.outboxState != OutboxState.DRAFT) return false
        val item = dao.getItem(outboxId) ?: return false
        if (item.photos.size >= com.jandrishti.app.core.common.Catalogs.MAX_PHOTOS) {
            runCatching { File(localPath).delete() }
            return false
        }
        val nextPosition = (item.photos.maxOfOrNull { it.position } ?: -1) + 1
        val newId = dao.insertPhoto(OutboxPhotoEntity(outboxId = outboxId, localPath = localPath, position = nextPosition))
        dao.update(existing.copy(updatedAt = System.currentTimeMillis()))
        return newId > 0
    }

    suspend fun removePhoto(photoId: Long) {
        val photo = dao.getPhoto(photoId) ?: return
        dao.deletePhoto(photoId)
        runCatching { File(photo.localPath).delete() }
    }

    suspend fun discard(id: String) {
        val item = dao.getItem(id) ?: return
        if (item.item.outboxState == OutboxState.SUBMITTED) return
        scheduler.cancel(id)
        item.photos.forEach { photo -> runCatching { File(photo.localPath).delete() } }
        dao.deleteItem(id)
    }

    /**
     * Validates the draft, persists idempotencyKey + QUEUED before scheduling WorkManager.
     * The draft is only removed from the DRAFT view; its content stays intact for upload.
     */
    suspend fun queueSubmission(draftId: String): QueueOutcome {
        val item = dao.getItem(draftId) ?: return QueueOutcome.Error("Draft not found on this device.")
        val entity = item.item
        if (entity.outboxState != OutboxState.DRAFT) {
            return QueueOutcome.Error("This draft has already been queued.")
        }
        val errors = DraftValidator.validate(item.toDraftInput())
        if (errors.isNotEmpty()) return QueueOutcome.Invalid(errors)
        val session = preferences.currentSession()
        if (!session.isSignedIn) return QueueOutcome.NotSignedIn

        val now = System.currentTimeMillis()
        val key = entity.idempotencyKey?.takeIf { Idempotency.isValid(it) } ?: Idempotency.newKey()
        val queued = entity.copy(
            state = OutboxState.QUEUED.name,
            idempotencyKey = key,
            errorMessage = null,
            updatedAt = now,
        )
        if (!entity.outboxState.canTransitionTo(OutboxState.QUEUED)) {
            return QueueOutcome.Error("This report can't be queued right now.")
        }
        dao.update(queued)
        scheduler.enqueue(draftId)
        return QueueOutcome.Queued(draftId)
    }

    /**
     * Manual retry for FAILED items. Keeps the same Idempotency-Key and any uploaded media IDs,
     * so a retry can never create a duplicate report.
     */
    suspend fun retryFailed(id: String): QueueOutcome {
        val entity = dao.getEntity(id) ?: return QueueOutcome.Error("Report not found on this device.")
        if (entity.outboxState != OutboxState.FAILED) {
            return QueueOutcome.Error("Only failed uploads can be retried.")
        }
        val session = preferences.currentSession()
        if (session.accessToken.isNullOrBlank() || session.refreshToken.isNullOrBlank()) {
            return QueueOutcome.Error("Session expired. Sign in and retry.")
        }
        if (!entity.outboxState.canTransitionTo(OutboxState.QUEUED)) {
            return QueueOutcome.Error("This report can't be retried.")
        }
        val key = entity.idempotencyKey?.takeIf { Idempotency.isValid(it) } ?: Idempotency.newKey()
        dao.update(
            entity.copy(
                state = OutboxState.QUEUED.name,
                idempotencyKey = key,
                errorMessage = null,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        scheduler.enqueue(id)
        return QueueOutcome.Queued(id)
    }
}

fun OutboxWithPhotos.toDraftInput(): DraftInput = DraftInput(
    category = item.category,
    title = item.title,
    description = item.description,
    addressText = item.addressText,
    latitude = item.latitude,
    longitude = item.longitude,
    photoCount = photos.size,
)
