package com.jandrishti.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [OutboxEntity::class, OutboxPhotoEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class JanDrishtiDatabase : RoomDatabase() {
    abstract fun outboxDao(): OutboxDao
}
