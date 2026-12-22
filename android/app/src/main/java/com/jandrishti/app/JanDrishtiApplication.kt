package com.jandrishti.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Application entry point.
 *
 * Hilt provides dependencies and the custom [HiltWorkerFactory] so the outbox upload
 * worker can receive repositories/API clients. WorkManager's default initializer is
 * removed in AndroidManifest.xml and initialised here on demand.
 */
@HiltAndroidApp
class JanDrishtiApplication : Application(), Configuration.Provider {
    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
}
