package com.calcx.app.update

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

/**
 * Periodically checks for updates in the background (when enabled). Silently
 * updates the status and lets the notification manager announce a new version.
 */
@HiltWorker
class PeriodicUpdateCheckWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val repository: UpdateRepository,
    private val settings: UpdateSettingsRepository
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val enabled = settings.autoCheck.first()
        if (!enabled) return Result.success()

        val channel = settings.channel.first()

        val result = repository.checkForUpdates(channel)
        return when (result) {
            is CheckResult.Available -> Result.success()
            is CheckResult.UpToDate -> Result.success()
            is CheckResult.Error -> Result.retry()
        }
    }
}
