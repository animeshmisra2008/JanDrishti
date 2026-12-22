package com.jandrishti.app.feature.reports.data

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.jandrishti.app.feature.reports.worker.OutboxUploadWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Schedules one unique, network-constrained WorkManager chain per outbox item. */
@Singleton
class OutboxScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun enqueue(outboxId: String) {
        val request = OneTimeWorkRequestBuilder<OutboxUploadWorker>()
            .setInputData(workDataOf(OutboxUploadWorker.KEY_OUTBOX_ID to outboxId))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, MIN_BACKOFF_SECONDS, TimeUnit.SECONDS)
            .addTag(TAG_OUTBOX)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(workName(outboxId), ExistingWorkPolicy.KEEP, request)
    }

    fun cancel(outboxId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(outboxId))
    }

    fun workName(outboxId: String): String = "outbox-upload-$outboxId"

    companion object {
        const val TAG_OUTBOX = "outbox-upload"
        const val MIN_BACKOFF_SECONDS = 15L
    }
}
