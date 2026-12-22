package com.jandrishti.app.core.database

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.jandrishti.app.core.common.OutboxState

/**
 * One row per report lifecycle: editable draft -> queued -> uploading -> submitted / failed.
 * Only one row may be in DRAFT at a time; submitted rows are kept as local history.
 */
@Entity(tableName = "outbox_items")
data class OutboxEntity(
    @PrimaryKey val id: String,
    val category: String? = null,
    val title: String = "",
    val description: String = "",
    val landmark: String = "",
    val addressText: String = "",
    val ward: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val state: String = OutboxState.DRAFT.name,
    val idempotencyKey: String? = null,
    val serverReportId: String? = null,
    val trackingCode: String? = null,
    val serverStatus: String? = null,
    val serverStatusLabel: String? = null,
    val errorMessage: String? = null,
    val attemptCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val outboxState: OutboxState get() = OutboxState.parse(state)
}

@Entity(
    tableName = "outbox_photos",
    foreignKeys = [
        ForeignKey(
            entity = OutboxEntity::class,
            parentColumns = ["id"],
            childColumns = ["outboxId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("outboxId")],
)
data class OutboxPhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val outboxId: String,
    val localPath: String,
    val remoteMediaId: String? = null,
    val position: Int = 0,
)

data class OutboxWithPhotos(
    @Embedded val item: OutboxEntity,
    @Relation(parentColumn = "id", entityColumn = "outboxId")
    val photos: List<OutboxPhotoEntity>,
) {
    val orderedPhotos: List<OutboxPhotoEntity>
        get() = photos.sortedWith(compareBy<OutboxPhotoEntity> { it.position }.thenBy { it.id })
}
