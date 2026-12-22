package com.jandrishti.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface OutboxDao {
    @Transaction
    @Query("SELECT * FROM outbox_items WHERE state = 'DRAFT' ORDER BY updatedAt DESC LIMIT 1")
    fun observeDraft(): Flow<OutboxWithPhotos?>

    @Transaction
    @Query("SELECT * FROM outbox_items WHERE id = :id")
    fun observeItem(id: String): Flow<OutboxWithPhotos?>

    @Transaction
    @Query("SELECT * FROM outbox_items ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<OutboxWithPhotos>>

    @Transaction
    @Query("SELECT * FROM outbox_items WHERE state != 'SUBMITTED' ORDER BY updatedAt DESC")
    fun observeUnsubmitted(): Flow<List<OutboxWithPhotos>>

    @Transaction
    @Query("SELECT * FROM outbox_items WHERE id = :id")
    suspend fun getItem(id: String): OutboxWithPhotos?

    @Query("SELECT * FROM outbox_items WHERE id = :id")
    suspend fun getEntity(id: String): OutboxEntity?

    @Query("SELECT * FROM outbox_items WHERE state = 'DRAFT' ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getDraft(): OutboxEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: OutboxEntity)

    @Update
    suspend fun update(item: OutboxEntity)

    @Insert
    suspend fun insertPhoto(photo: OutboxPhotoEntity): Long

    @Query("DELETE FROM outbox_photos WHERE id = :photoId")
    suspend fun deletePhoto(photoId: Long)

    @Query("SELECT * FROM outbox_photos WHERE id = :photoId")
    suspend fun getPhoto(photoId: Long): OutboxPhotoEntity?

    @Query("UPDATE outbox_photos SET remoteMediaId = :mediaId WHERE id = :photoId")
    suspend fun setPhotoRemoteId(photoId: Long, mediaId: String)

    @Query("DELETE FROM outbox_photos WHERE outboxId = :outboxId")
    suspend fun deletePhotosFor(outboxId: String)

    @Query("DELETE FROM outbox_items WHERE id = :id AND state != 'SUBMITTED'")
    suspend fun deleteItem(id: String)
}
